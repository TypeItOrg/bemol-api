package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstitutionalAcademicReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilityDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilityReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstrumentAvailabilityDetailUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstrumentAvailabilityReportUseCase;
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
  private final GetInstrumentAvailabilityReportUseCase instrumentAvailabilityReport;
  private final GetInstrumentAvailabilityDetailUseCase instrumentAvailabilityDetail;

  @GetMapping(version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public InstitutionalAcademicReportResponse get(
      @PathVariable final UUID institutionId, @RequestParam final UUID academicYearId) {
    return report.execute(institutionId, academicYearId);
  }

  @GetMapping(value = "/instruments", version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public InstrumentAvailabilityReportResponse getInstrumentAvailability(
      @PathVariable final UUID institutionId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId,
      @RequestParam(required = false) final @Nullable UUID instrumentId) {
    return instrumentAvailabilityReport.execute(
        institutionId, academicYearId, trainingPathId, instrumentId);
  }

  @GetMapping(value = "/instruments/{instrumentId}", version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public InstrumentAvailabilityDetailResponse getInstrumentAvailabilityDetail(
      @PathVariable final UUID institutionId,
      @PathVariable final UUID instrumentId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId) {
    return instrumentAvailabilityDetail.execute(
        institutionId, instrumentId, academicYearId, trainingPathId);
  }
}
