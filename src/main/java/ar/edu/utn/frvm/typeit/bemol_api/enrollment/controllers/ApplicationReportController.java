package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_APPLICATIONS_READ;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportResponse.Level;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.ApplicationReportExportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.ApplicationReportUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
@RequestMapping("/institutions/{institutionId}/academic-reports/applications")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class ApplicationReportController {
  private final ApplicationReportUseCase applications;
  private final ApplicationReportExportUseCase exports;

  @GetMapping(version = Version.V1)
  @RequiresPermission(REPORT_APPLICATIONS_READ)
  public ResponseEntity<ApplicationReportResponse> report(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final ApplicationReportQuery query,
      @PageableDefault(size = 10) final Pageable page) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(applications.report(institutionId, query, page));
  }

  @GetMapping(value = "/levels", version = Version.V1)
  @RequiresPermission(REPORT_APPLICATIONS_READ)
  public ResponseEntity<PaginatedResponse<Level>> levels(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final ApplicationReportQuery query,
      @RequestParam(required = false) final @Nullable UUID id,
      @RequestParam(required = false) @Size(max = 100) final @Nullable String search,
      @PageableDefault(size = 20) final Pageable page) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(applications.levels(institutionId, query, id, search, page));
  }

  @GetMapping(value = "/export/pdf-data", version = Version.V1)
  @RequiresPermission(REPORT_APPLICATIONS_READ)
  public ResponseEntity<ReportExport.PdfData> pdf(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final ApplicationReportQuery query) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(exports.pdf(institutionId, query));
  }

  @GetMapping(value = "/export/xlsx", version = Version.V1)
  @RequiresPermission(REPORT_APPLICATIONS_READ)
  public ResponseEntity<byte[]> xlsx(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final ApplicationReportQuery query) {
    final var file = exports.xlsx(institutionId, query);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(file.fileName()).build().toString())
        .body(file.bytes());
  }
}
