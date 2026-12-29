package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_STUDENT_HISTORY_READ;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryOption;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryResponse.Student;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.StudentHistoryExportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.StudentHistoryUseCase;
import jakarta.validation.Valid;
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
@RequestMapping("/institutions/{institutionId}/academic-reports/student-history")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class StudentHistoryController {
  private final StudentHistoryUseCase results;
  private final StudentHistoryExportUseCase export;

  @GetMapping(version = Version.V1)
  @RequiresPermission(REPORT_STUDENT_HISTORY_READ)
  public ResponseEntity<StudentHistoryResponse> report(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final StudentHistoryQuery query,
      @PageableDefault(size = 10) final Pageable page) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(results.report(institutionId, query, page));
  }

  @GetMapping(value = "/students", version = Version.V1)
  @RequiresPermission(REPORT_STUDENT_HISTORY_READ)
  public ResponseEntity<PaginatedResponse<Student>> students(
      @PathVariable final UUID institutionId,
      @RequestParam(required = false) final @Nullable String search,
      @PageableDefault(size = 20) final Pageable page) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(results.students(institutionId, search, page));
  }

  @GetMapping(value = "/options", version = Version.V1)
  @RequiresPermission(REPORT_STUDENT_HISTORY_READ)
  public ResponseEntity<PaginatedResponse<StudentHistoryOption>> options(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final StudentHistoryQuery query,
      @RequestParam final StudentHistoryOption.Kind kind,
      @RequestParam(required = false) final @Nullable UUID optionId,
      @RequestParam(required = false) final @Nullable String search,
      @PageableDefault(size = 20) final Pageable page) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(results.options(institutionId, query, kind, optionId, search, page));
  }

  @GetMapping(value = "/export/pdf-data", version = Version.V1)
  @RequiresPermission(REPORT_STUDENT_HISTORY_READ)
  public ResponseEntity<ReportExport.PdfData> pdf(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final StudentHistoryQuery query) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(export.pdf(institutionId, query));
  }

  @GetMapping(value = "/export/xlsx", version = Version.V1)
  @RequiresPermission(REPORT_STUDENT_HISTORY_READ)
  public ResponseEntity<byte[]> xlsx(
      @PathVariable final UUID institutionId,
      @Valid @ModelAttribute final StudentHistoryQuery query) {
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
