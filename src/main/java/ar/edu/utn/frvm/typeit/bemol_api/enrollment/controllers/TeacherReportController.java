package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_TEACHERS_READ;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherReportDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherStudentCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.TeacherReportExportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.TeacherReportUseCase;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/institutions/{institutionId}/academic-reports/teachers")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class TeacherReportController {
  private final TeacherReportUseCase reports;
  private final TeacherReportExportUseCase export;

  @GetMapping(version = Version.V1)
  @RequiresPermission(REPORT_TEACHERS_READ)
  public PaginatedResponse<TeacherStudentCountResponse> teachers(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final TeacherReportQuery query,
      @PageableDefault(size = 10) final Pageable page) {
    return reports.summary(institutionId, query, page);
  }

  @GetMapping(value = "/classes", version = Version.V1)
  @RequiresPermission(REPORT_TEACHERS_READ)
  public PaginatedResponse<InstrumentReportClassResponse> classes(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final TeacherReportQuery query,
      @PageableDefault(size = 10) final Pageable page) {
    return reports.classes(institutionId, query, page);
  }

  @GetMapping(value = "/roster", version = Version.V1)
  @RequiresPermission(REPORT_TEACHERS_READ)
  public ResponseEntity<TeacherReportDetailResponse> roster(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final TeacherReportQuery query,
      @PageableDefault(size = 10) final Pageable page) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(reports.roster(institutionId, query, page));
  }

  @GetMapping(value = "/export/pdf-data", version = Version.V1)
  @RequiresPermission(REPORT_TEACHERS_READ)
  public ResponseEntity<ReportExport.PdfData> pdf(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final TeacherReportQuery query) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(export.pdf(institutionId, query));
  }

  @GetMapping(value = "/export/xlsx", version = Version.V1)
  @RequiresPermission(REPORT_TEACHERS_READ)
  public ResponseEntity<byte[]> xlsx(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final TeacherReportQuery query) {
    final var file = export.xlsx(institutionId, query);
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
