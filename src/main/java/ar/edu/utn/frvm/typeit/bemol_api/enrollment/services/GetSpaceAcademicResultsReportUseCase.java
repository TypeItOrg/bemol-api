package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicLevelRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.StudyPlanRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.SpaceAcademicResultsRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultLevelOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultsReportResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetSpaceAcademicResultsReportUseCase {
  private final SpaceAcademicResultsRepository resultsRepository;
  private final StudyPlanRepository studyPlans;
  private final AcademicLevelRepository academicLevels;
  private final ScopedAuthorizationService authorization;

  @Transactional(readOnly = true)
  public SpaceAcademicResultsReportResponse execute(
      final UUID institutionId,
      final @Nullable UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final @Nullable UUID studyPlanId,
      final @Nullable UUID academicLevelId) {
    final var access = authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ);
    final boolean allPaths = access.institutional();

    if (!allPaths && access.trainingPathIds().isEmpty()) {
      return new SpaceAcademicResultsReportResponse(0, 0, List.of(), List.of());
    }

    if (trainingPathId != null && !access.includes(trainingPathId)) {
      return new SpaceAcademicResultsReportResponse(0, 0, List.of(), List.of());
    }

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var availableLevels = resolveAvailableLevels(institutionId, studyPlanId, allPaths, paths);
    final var rows =
        resultsRepository.findValidResults(
            institutionId,
            academicYearId,
            trainingPathId,
            studyPlanId,
            academicLevelId,
            null,
            allPaths,
            paths);
    final var spaces = SpaceAcademicResultsAggregator.summarizeSpaces(rows);

    int approvedTotal = 0;
    int regularizedTotal = 0;
    for (final var space : spaces) {
      approvedTotal += space.approvedCount();
      regularizedTotal += space.regularizedCount();
    }

    return new SpaceAcademicResultsReportResponse(
        approvedTotal, regularizedTotal, spaces, availableLevels);
  }

  private List<SpaceAcademicResultLevelOptionResponse> resolveAvailableLevels(
      final UUID institutionId,
      final @Nullable UUID studyPlanId,
      final boolean allPaths,
      final Set<UUID> paths) {
    if (studyPlanId == null) {
      return List.of();
    }

    final boolean planVisible =
        studyPlans
            .findByIdAndInstitution_Id(studyPlanId, institutionId)
            .filter(plan -> plan.getDeletedAt() == null)
            .map(plan -> allPaths || paths.contains(plan.getTrainingPath().getId()))
            .orElse(false);

    if (!planVisible) {
      return List.of();
    }

    return academicLevels.findByStudyPlan_IdOrderByDisplayOrderAsc(studyPlanId).stream()
        .map(
            level ->
                new SpaceAcademicResultLevelOptionResponse(
                    level.getId(), level.getName(), level.getDisplayOrder()))
        .toList();
  }
}
