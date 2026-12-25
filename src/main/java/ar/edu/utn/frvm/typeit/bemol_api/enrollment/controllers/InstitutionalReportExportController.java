package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_INSTRUMENTS_READ;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentExportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.InstrumentReportExportUseCase;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/institutions/{institutionId}/academic-reports/instruments/export")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class InstitutionalReportExportController {
  private static final String XLSX =
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

  private final InstrumentReportExportUseCase export;

  @GetMapping(value = "/xlsx", version = Version.V1)
  @RequiresPermission(REPORT_INSTRUMENTS_READ)
  public ResponseEntity<byte[]> xlsx(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final InstrumentExportQuery query) {
    final var workbook = export.xlsx(institutionId, query);
    final var disposition = ContentDisposition.attachment().filename(workbook.fileName()).build();

    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .contentType(MediaType.parseMediaType(XLSX))
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .body(workbook.bytes());
  }

  @GetMapping(value = "/pdf-data", version = Version.V1)
  @RequiresPermission(REPORT_INSTRUMENTS_READ)
  public ResponseEntity<ReportExport.PdfData> pdfData(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final InstrumentExportQuery query) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(export.pdfData(institutionId, query));
  }
}
