package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceAcademicResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstitutionalAcademicReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultsReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetSpaceAcademicResultDetailUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetSpaceAcademicResultsReportUseCase;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/institutions/{institutionId}/academic-reports")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class InstitutionalAcademicReportController {

  private final GetInstitutionalAcademicReportUseCase report;
  private final GetSpaceAcademicResultsReportUseCase spaceResults;
  private final GetSpaceAcademicResultDetailUseCase spaceResultDetail;

  @GetMapping(version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public InstitutionalAcademicReportResponse get(
      @PathVariable final UUID institutionId, @RequestParam final UUID academicYearId) {
    return report.execute(institutionId, academicYearId);
  }

  @GetMapping(value = "/space-results", version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public SpaceAcademicResultsReportResponse spaceResults(
      @PathVariable final UUID institutionId,
      @RequestParam(required = false) final @Nullable UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId,
      @RequestParam(required = false) final @Nullable UUID studyPlanId,
      @RequestParam(required = false) final @Nullable UUID academicLevelId) {
    return spaceResults.execute(
        institutionId, academicYearId, trainingPathId, studyPlanId, academicLevelId);
  }

  @GetMapping(value = "/space-results/{studyPlanSpaceId}/students", version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public SpaceAcademicResultDetailResponse spaceResultStudents(
      @PathVariable final UUID institutionId,
      @PathVariable final UUID studyPlanSpaceId,
      @RequestParam(required = false) final @Nullable UUID academicYearId,
      @RequestParam(defaultValue = "ALL") final SpaceAcademicResultCategory category) {
    return spaceResultDetail.execute(institutionId, studyPlanSpaceId, academicYearId, category);
  }
}
