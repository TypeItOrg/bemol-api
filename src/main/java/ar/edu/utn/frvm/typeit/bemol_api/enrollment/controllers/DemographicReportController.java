package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_DEMOGRAPHICS_READ;

import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.AcademicSelectionOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.DemographicReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.DemographicReportUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/institutions/{institutionId}/academic-reports/demographics")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class DemographicReportController {
  private final DemographicReportUseCase reports;
  private final DemographicReportExport export;

  @GetMapping(version = Version.V1)
  @RequiresPermission(REPORT_DEMOGRAPHICS_READ)
  public ResponseEntity<DemographicReportResponse> report(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final DemographicReportQuery query) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(reports.report(institutionId, query));
  }

  @GetMapping(value = "/levels", version = Version.V1)
  @RequiresPermission(REPORT_DEMOGRAPHICS_READ)
  public PaginatedResponse<AcademicSelectionOptionResponse> levels(
      @PathVariable final UUID institutionId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId,
      @RequestParam(required = false) final @Nullable UUID id,
      @RequestParam(required = false) @Size(max = 100) final @Nullable String search,
      final Pageable page) {
    return reports.levels(institutionId, academicYearId, trainingPathId, id, search, page);
  }

  @GetMapping(value = "/export/pdf-data", version = Version.V1)
  @RequiresPermission(REPORT_DEMOGRAPHICS_READ)
  public ResponseEntity<ReportExport.PdfData> pdf(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final DemographicReportQuery query) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(export.pdfData(institutionId, reports.report(institutionId, query)));
  }

  @GetMapping(value = "/export/xlsx", version = Version.V1)
  @RequiresPermission(REPORT_DEMOGRAPHICS_READ)
  public ResponseEntity<byte[]> xlsx(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final DemographicReportQuery query) {
    final var workbook = export.xlsx(reports.report(institutionId, query));
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(workbook.fileName()).build().toString())
        .body(workbook.bytes());
  }
}
