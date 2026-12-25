package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.*;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresAnyPermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicReportSection;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstitutionalAcademicReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.InstrumentReportUseCase;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
  private final InstrumentReportUseCase instrumentReport;

  @GetMapping(version = Version.V1)
  @RequiresAnyPermission({
    REPORT_OVERVIEW_READ,
    REPORT_INSTRUMENTS_READ,
    REPORT_TEACHERS_READ,
    REPORT_SPACE_RESULTS_READ
  })
  public InstitutionalAcademicReportResponse get(
      @PathVariable final UUID institutionId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable AcademicReportSection section) {
    return report.execute(institutionId, academicYearId, section);
  }

  @GetMapping(value = "/instruments", version = Version.V1)
  @RequiresPermission(REPORT_INSTRUMENTS_READ)
  public PaginatedResponse<InstrumentEnrollmentCountResponse> instruments(
      @PathVariable final UUID institutionId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId,
      @RequestParam(required = false) final @Nullable UUID instrumentId,
      @RequestParam(required = false) @Size(max = 100) final @Nullable String search,
      @PageableDefault(size = 10) final Pageable pageable) {
    return instrumentReport.list(
        institutionId, academicYearId, trainingPathId, instrumentId, search, pageable);
  }

  @GetMapping(value = "/instruments/options", version = Version.V1)
  @RequiresPermission(REPORT_INSTRUMENTS_READ)
  public PaginatedResponse<InstrumentReportOptionResponse> instrumentOptions(
      @PathVariable final UUID institutionId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId,
      @RequestParam(required = false) final @Nullable UUID id,
      @RequestParam(required = false) @Size(max = 100) final @Nullable String search,
      @PageableDefault(size = 20) final Pageable pageable) {
    return instrumentReport.options(
        institutionId, academicYearId, trainingPathId, id, search, pageable);
  }

  @GetMapping(value = "/instruments/{instrumentId}/classes", version = Version.V1)
  @RequiresPermission(REPORT_INSTRUMENTS_READ)
  public PaginatedResponse<InstrumentReportClassResponse> instrumentClasses(
      @PathVariable final UUID institutionId,
      @PathVariable final UUID instrumentId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId,
      @PageableDefault(size = 10) final Pageable pageable) {
    return instrumentReport.classes(
        institutionId, academicYearId, trainingPathId, instrumentId, pageable);
  }

  @GetMapping(value = "/instruments/{instrumentId}", version = Version.V1)
  @RequiresPermission(REPORT_INSTRUMENTS_READ)
  public InstrumentReportDetailResponse instrument(
      @PathVariable final UUID institutionId,
      @PathVariable final UUID instrumentId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId,
      @RequestParam(required = false) final @Nullable UUID classId,
      @RequestParam(required = false) final @Nullable CourseEnrollmentStatus status,
      @RequestParam(required = false) final @Nullable AcademicEnrollmentStatus academicStatus,
      @PageableDefault(size = 10) final Pageable pageable) {
    return instrumentReport.detail(
        institutionId,
        academicYearId,
        trainingPathId,
        instrumentId,
        classId,
        status,
        academicStatus,
        pageable);
  }
}
