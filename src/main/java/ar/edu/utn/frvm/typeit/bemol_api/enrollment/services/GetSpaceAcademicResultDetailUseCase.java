package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.StudyPlanSpaceRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.ScopedResource;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AcademicAccessGuard;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceAcademicResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.SpaceAcademicResultsRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultDetailResponse;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetSpaceAcademicResultDetailUseCase {
  private final AcademicAccessGuard accessGuard;
  private final ScopedAuthorizationService authorization;
  private final StudyPlanSpaceRepository studyPlanSpaces;
  private final SpaceAcademicResultsRepository resultsRepository;

  @Transactional(readOnly = true)
  public SpaceAcademicResultDetailResponse execute(
      final UUID institutionId,
      final UUID studyPlanSpaceId,
      final @Nullable UUID academicYearId,
      final SpaceAcademicResultCategory category) {
    accessGuard.require(
        PermissionCode.COURSE_ENROLLMENT_READ,
        institutionId,
        ScopedResource.STUDY_PLAN_SPACE,
        studyPlanSpaceId);

    final var space =
        studyPlanSpaces
            .findDetailsByIdAndInstitutionId(studyPlanSpaceId, institutionId)
            .orElseThrow(ScopedResourceNotFoundException::new);

    final var access = authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ);
    final boolean allPaths = access.institutional();
    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();

    final var rows =
        resultsRepository.findValidResults(
            institutionId, academicYearId, null, null, null, studyPlanSpaceId, allPaths, paths);
    final var detail = SpaceAcademicResultsAggregator.buildDetailStudents(rows, category);

    final var plan = space.getStudyPlan();
    final var path = plan.getTrainingPath();
    final var level = space.getAcademicLevel();

    return new SpaceAcademicResultDetailResponse(
        space.getId(),
        space.getAcademicSpace().getName(),
        path.getId(),
        path.getName(),
        plan.getId(),
        plan.getName(),
        plan.getVersionNumber(),
        level == null ? null : level.getId(),
        level == null ? null : level.getName(),
        detail.approvedCount(),
        detail.regularizedCount(),
        detail.students());
  }
}
