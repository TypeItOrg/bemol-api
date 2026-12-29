package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_STUDENT_HISTORY_READ;
import static ar.edu.utn.frvm.typeit.bemol_api.security.handlers.SecurityErrorMessages.DEFAULT_FORBIDDEN_MESSAGE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.TrainingPathNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.TrainingPathRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.search.SearchNormalization;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEvidence;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.StudentHistoryRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryOption;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryOption.Kind;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryResponse.Achievement;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryResponse.Student;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentHistoryUseCase {
  private static final Set<UUID> UNRESTRICTED = Set.of(new UUID(0, 0));
  private static final List<String> PASSING =
      AcademicEvidence.PASSING_RESULTS.stream().map(status -> status.name()).toList();
  private static final List<String> EFFECTIVE =
      AcademicEvidence.EFFECTIVE_ENROLLMENTS.stream().map(status -> status.name()).toList();
  private static final List<String> ACHIEVEMENTS =
      AcademicEvidence.ACHIEVEMENTS.stream().map(status -> status.name()).toList();

  private final ScopedAuthorizationService authorization;
  private final TrainingPathRepository paths;
  private final StudentHistoryRepository history;

  public PaginatedResponse<Student> students(
      final UUID institutionId, final @Nullable String search, final Pageable page) {
    return PaginatedResponse.from(students(scope(institutionId, null), null, search, page));
  }

  public StudentHistoryResponse report(
      final UUID institutionId, final StudentHistoryQuery query, final Pageable page) {
    final var scope = scope(institutionId, query.trainingPathId());
    final var student = student(scope, query.studentId());
    final var rows =
        history.achievements(
            institutionId,
            student.id(),
            scope.allPaths(),
            scope.paths(),
            query.trainingPathId(),
            query.studyPlanId(),
            query.levelId(),
            query.academicYearId(),
            query.academicStatus() == null ? null : query.academicStatus().name(),
            PASSING,
            EFFECTIVE,
            ACHIEVEMENTS,
            ReportPages.unsorted(page));
    return new StudentHistoryResponse(
        student,
        PaginatedResponse.from(
            rows.map(
                row ->
                    new Achievement(
                        row.getSpaceId(),
                        row.getSpaceName(),
                        row.getStudyPlanName(),
                        row.getStudyPlanVersion(),
                        row.getTrainingPathName(),
                        row.getAcademicLevelName(),
                        row.getAcademicLevelNumber(),
                        row.getAcademicYear(),
                        AcademicEnrollmentStatus.valueOf(row.getAcademicStatus())))));
  }

  public PaginatedResponse<StudentHistoryOption> options(
      final UUID institutionId,
      final StudentHistoryQuery query,
      final Kind kind,
      final @Nullable UUID optionId,
      final @Nullable String search,
      final Pageable page) {
    final var pathId = kind == Kind.PATH ? null : query.trainingPathId();
    final var scope = scope(institutionId, pathId);
    student(scope, query.studentId());
    final var rows =
        history.options(
            institutionId,
            query.studentId(),
            scope.allPaths(),
            scope.paths(),
            pathId,
            kind == Kind.LEVEL || kind == Kind.YEAR ? query.studyPlanId() : null,
            kind == Kind.YEAR ? query.levelId() : null,
            kind.name(),
            optionId,
            normalize(search),
            ReportPages.unsorted(page));
    return PaginatedResponse.from(
        rows.map(row -> new StudentHistoryOption(row.getId(), row.getName())));
  }

  private Student student(final Scope scope, final UUID id) {
    return students(scope, id, null, PageRequest.of(0, 1)).stream()
        .findFirst()
        .orElseThrow(ScopedResourceNotFoundException::new);
  }

  private Page<Student> students(
      final Scope scope,
      final @Nullable UUID id,
      final @Nullable String search,
      final Pageable page) {
    return history
        .students(
            scope.institutionId(),
            scope.allPaths(),
            scope.paths(),
            id,
            normalize(search),
            ReportPages.unsorted(page))
        .map(
            row ->
                new Student(
                    row.getId(), row.getFirstName(), row.getLastName(), row.getFileNumber()));
  }

  private Scope scope(final UUID institutionId, final @Nullable UUID pathId) {
    final var access = authorization.managementAccess(REPORT_STUDENT_HISTORY_READ);
    if (!access.institutional() && access.trainingPathIds().isEmpty()) {
      throw new AccessDeniedException(DEFAULT_FORBIDDEN_MESSAGE);
    }
    if (pathId != null
        && (!access.includes(pathId)
            || paths.findByIdAndInstitution_Id(pathId, institutionId).isEmpty())) {
      throw new TrainingPathNotFoundException();
    }
    return new Scope(
        institutionId,
        access.institutional(),
        access.institutional() ? UNRESTRICTED : access.trainingPathIds());
  }

  private static @Nullable String normalize(final @Nullable String search) {
    final var value = SearchNormalization.normalizeSearch(search);
    return value == null ? null : SearchNormalization.normalizeForComparison(value);
  }

  private record Scope(UUID institutionId, boolean allPaths, Set<UUID> paths) {}
}
