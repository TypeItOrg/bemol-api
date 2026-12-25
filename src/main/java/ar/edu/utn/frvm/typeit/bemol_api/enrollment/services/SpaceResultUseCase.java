package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_SPACE_RESULTS_READ;
import static ar.edu.utn.frvm.typeit.bemol_api.security.handlers.SecurityErrorMessages.DEFAULT_FORBIDDEN_MESSAGE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicLevelNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.StudyPlanNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.StudyPlanSpaceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.TrainingPathNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicLevelRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.StudyPlanRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.TrainingPathRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.AcademicSelectionOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.search.SearchNormalization;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.InstrumentReportExportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstitutionalAcademicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.SpaceResultRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApprovedSpaceCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceResultQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceResultRosterResponse;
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
public class SpaceResultUseCase {
  private static final Set<UUID> UNRESTRICTED = Set.of(new UUID(0, 0));

  private final ScopedAuthorizationService authorization;
  private final AcademicYearRepository years;
  private final TrainingPathRepository paths;
  private final StudyPlanRepository plans;
  private final AcademicLevelRepository levels;
  private final InstitutionalAcademicReportRepository reports;
  private final SpaceResultRepository results;

  @Transactional(readOnly = true)
  public PaginatedResponse<ApprovedSpaceCountResponse> summary(
      final UUID institutionId, final SpaceResultQuery query, final Pageable page) {
    final var scope = scope(institutionId, query);
    return PaginatedResponse.from(summaryPage(scope, query, normalize(query.search()), page));
  }

  @Transactional(readOnly = true)
  public SpaceResultRosterResponse roster(
      final UUID institutionId, final SpaceResultQuery query, final Pageable page) {
    final var scope = scope(institutionId, query);
    final var spaceId = query.spaceId();
    final var category = query.category();
    if (spaceId == null || category == null) {
      throw new InstrumentReportExportException(EnrollmentMessages.SPACE_RESULT_CATEGORY_REQUIRED);
    }
    final var space =
        summaryPage(scope, query, null, PageRequest.of(0, 1)).stream()
            .findFirst()
            .orElseThrow(StudyPlanSpaceNotFoundException::new);
    final var students =
        results.roster(
            institutionId,
            query.academicYearId(),
            scope.allPaths(),
            scope.paths(),
            query.studyPlanId(),
            query.levelId(),
            spaceId,
            category == SpaceResultCategory.APPROVED,
            unsorted(page));

    return new SpaceResultRosterResponse(space, category, PaginatedResponse.from(students));
  }

  @Transactional(readOnly = true)
  public PaginatedResponse<AcademicSelectionOptionResponse> levelOptions(
      final UUID institutionId, final SpaceResultQuery query, final Pageable page) {
    final var scope = scope(institutionId, query);
    final var options =
        levels.findResultFilterOptions(
            institutionId,
            query.academicYearId(),
            scope.allPaths(),
            scope.paths(),
            query.studyPlanId(),
            query.levelId(),
            normalize(query.search()),
            unsorted(page));
    return PaginatedResponse.from(
        options.map(
            level ->
                new AcademicSelectionOptionResponse(
                    level.getId(),
                    level.getName() + " · " + level.getStudyPlan().getName(),
                    null,
                    level.getStudyPlan().getTrainingPath().getId(),
                    level.getStudyPlan().getTrainingPath().getName(),
                    level.getStudyPlan().getVersionNumber(),
                    null,
                    null,
                    null)));
  }

  private Page<ApprovedSpaceCountResponse> summaryPage(
      final Scope scope,
      final SpaceResultQuery query,
      final @Nullable String search,
      final Pageable page) {
    return results.countApprovalsBySpace(
        scope.institutionId(),
        query.academicYearId(),
        scope.allPaths(),
        scope.paths(),
        query.studyPlanId(),
        query.levelId(),
        query.spaceId(),
        search,
        unsorted(page));
  }

  private Scope scope(final UUID institutionId, final SpaceResultQuery query) {
    final var access = authorization.managementAccess(REPORT_SPACE_RESULTS_READ);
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
    if (pathId != null
        && (!access.includes(pathId)
            || paths.findByIdAndInstitution_Id(pathId, institutionId).isEmpty())) {
      throw new TrainingPathNotFoundException();
    }
    final boolean allPaths = pathId == null && access.institutional();
    final var allowedPaths = pathId != null ? Set.of(pathId) : access.trainingPathIds();
    final var scoped = new Scope(institutionId, allPaths, allPaths ? UNRESTRICTED : allowedPaths);
    validatePlanAndLevel(query, scoped);
    return scoped;
  }

  private void validatePlanAndLevel(final SpaceResultQuery query, final Scope scope) {
    final var planId = query.studyPlanId();
    if (planId != null) {
      plans
          .findByIdAndInstitution_Id(planId, scope.institutionId())
          .filter(plan -> scope.allows(plan.getTrainingPath().getId()))
          .orElseThrow(StudyPlanNotFoundException::new);
    }
    if (query.levelId() != null) {
      levels
          .findByIdAndStudyPlan_Institution_Id(query.levelId(), scope.institutionId())
          .filter(level -> scope.allows(level.getStudyPlan().getTrainingPath().getId()))
          .filter(level -> planId == null || planId.equals(level.getStudyPlan().getId()))
          .orElseThrow(AcademicLevelNotFoundException::new);
    }
  }

  private Pageable unsorted(final Pageable page) {
    return PageRequest.of(page.getPageNumber(), page.getPageSize());
  }

  private @Nullable String normalize(final @Nullable String search) {
    final var term = SearchNormalization.normalizeSearch(search);
    return term == null ? null : SearchNormalization.normalizeForComparison(term);
  }

  private record Scope(UUID institutionId, boolean allPaths, Set<UUID> paths) {
    boolean allows(final UUID pathId) {
      return allPaths || paths.contains(pathId);
    }
  }
}
