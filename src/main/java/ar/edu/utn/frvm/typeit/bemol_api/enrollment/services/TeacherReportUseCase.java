package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_TEACHERS_READ;
import static ar.edu.utn.frvm.typeit.bemol_api.security.handlers.SecurityErrorMessages.DEFAULT_FORBIDDEN_MESSAGE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.TrainingPathNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.TrainingPathRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.search.SearchNormalization;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstitutionalAcademicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherReportDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherStudentCountResponse;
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
public class TeacherReportUseCase {
  private static final Set<UUID> UNRESTRICTED = Set.of(new UUID(0, 0));

  private final ScopedAuthorizationService authorization;
  private final AcademicYearRepository years;
  private final TrainingPathRepository paths;
  private final InstitutionalAcademicReportRepository reports;
  private final AcademicReportClassDetailService detail;

  @Transactional(readOnly = true)
  public PaginatedResponse<TeacherStudentCountResponse> summary(
      final UUID institutionId, final TeacherReportQuery query, final Pageable page) {
    final var scope = scope(institutionId, query);
    final var search = SearchNormalization.normalizeSearch(query.search());
    return PaginatedResponse.from(
        teachers(
            scope,
            search == null ? null : SearchNormalization.normalizeForComparison(search),
            page));
  }

  @Transactional(readOnly = true)
  public TeacherReportDetailResponse roster(
      final UUID institutionId, final TeacherReportQuery query, final Pageable page) {
    final var scope = scope(institutionId, query);
    final var teacher = selectedTeacher(scope);
    final var roster =
        detail.roster(
            scope, query.classId(), query.status(), query.academicStatus(), unsorted(page));
    return new TeacherReportDetailResponse(
        teacher, roster.enrollments(), roster.selectedClassLabel());
  }

  @Transactional(readOnly = true)
  public PaginatedResponse<InstrumentReportClassResponse> classes(
      final UUID institutionId, final TeacherReportQuery query, final Pageable page) {
    final var scope = scope(institutionId, query);
    selectedTeacher(scope);
    return detail.classes(scope, unsorted(page));
  }

  private Page<TeacherStudentCountResponse> teachers(
      final AcademicReportClassDetailService.Scope scope,
      final @Nullable String search,
      final Pageable page) {
    return reports.countStudentsByTeacher(
        scope.institutionId(),
        scope.academicYearId(),
        scope.allPaths(),
        scope.paths(),
        scope.teacherId(),
        search,
        unsorted(page));
  }

  private TeacherStudentCountResponse selectedTeacher(
      final AcademicReportClassDetailService.Scope scope) {
    if (scope.teacherId() == null) {
      throw new ScopedResourceNotFoundException();
    }
    return teachers(scope, null, PageRequest.of(0, 1)).stream()
        .findFirst()
        .orElseThrow(ScopedResourceNotFoundException::new);
  }

  private Pageable unsorted(final Pageable page) {
    return PageRequest.of(page.getPageNumber(), page.getPageSize());
  }

  private AcademicReportClassDetailService.Scope scope(
      final UUID institutionId, final TeacherReportQuery query) {
    final var access = authorization.managementAccess(REPORT_TEACHERS_READ);
    if (!access.institutional() && access.trainingPathIds().isEmpty()) {
      throw new AccessDeniedException(DEFAULT_FORBIDDEN_MESSAGE);
    }
    final var yearId = query.academicYearId();
    if (years.findByIdAndInstitution_Id(yearId, institutionId).isEmpty()
        || (!access.institutional()
            && !reports.hasCoursesInPaths(institutionId, yearId, access.trainingPathIds()))) {
      throw new AcademicYearNotFoundException();
    }
    final var pathId = query.trainingPathId();
    if (pathId == null) {
      return new AcademicReportClassDetailService.Scope(
          institutionId,
          yearId,
          null,
          query.teacherId(),
          access.institutional(),
          access.institutional() ? UNRESTRICTED : access.trainingPathIds());
    }
    if (!access.includes(pathId)
        || paths.findByIdAndInstitution_Id(pathId, institutionId).isEmpty()) {
      throw new TrainingPathNotFoundException();
    }
    return new AcademicReportClassDetailService.Scope(
        institutionId, yearId, null, query.teacherId(), false, Set.of(pathId));
  }
}
