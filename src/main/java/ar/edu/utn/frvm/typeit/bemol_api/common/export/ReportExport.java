package ar.edu.utn.frvm.typeit.bemol_api.common.export;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Schema(requiredProperties = {"title", "fileName", "cutoffUtc", "filters", "columns", "totalRows"})
public record ReportExport(
    String title,
    String fileName,
    LocalDateTime cutoffUtc,
    Map<String, Object> filters,
    List<String> columns,
    long totalRows) {

  @Schema(requiredProperties = {"institution", "report", "rows"})
  public record PdfData(Institution institution, ReportExport report, List<List<Object>> rows) {}

  @Schema(requiredProperties = {"name", "address", "phone", "email"})
  public record Institution(String name, String address, String phone, String email) {}

  public record Workbook(String fileName, byte[] bytes) {}
}
