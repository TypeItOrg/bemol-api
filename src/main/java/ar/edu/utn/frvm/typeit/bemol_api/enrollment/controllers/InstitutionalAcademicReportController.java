package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstitutionalAcademicReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetDetailedEnrollmentReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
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
  private final GetDetailedEnrollmentReportUseCase detailedEnrollmentReport;

  @GetMapping(version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public InstitutionalAcademicReportResponse get(
      @PathVariable final UUID institutionId, @RequestParam final UUID academicYearId) {
    return report.execute(institutionId, academicYearId);
  }

  @GetMapping(value = "/enrollments", version = Version.V1)
  @RequiresPermission(PermissionCode.ENROLLMENT_APPLICATION_READ)
  public DetailedEnrollmentReportResponse getDetailedEnrollments(
      @PathVariable final UUID institutionId,
      @RequestParam(required = false) final @Nullable UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId,
      @RequestParam(required = false) final @Nullable UUID academicLevelId,
      @RequestParam(required = false) final @Nullable EnrollmentApplicationStatus status) {
    return detailedEnrollmentReport.execute(
        institutionId, academicYearId, trainingPathId, academicLevelId, status);
  }
}
