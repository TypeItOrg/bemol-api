package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportWorkbookWriter;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportResponse;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DemographicReportExport {
  private final ReportWorkbookWriter workbook;

  public ReportExport.Workbook xlsx(final DemographicReportResponse data) {
    final var pdf = pdfData(data);
    return workbook.write(pdf.report(), write -> pdf.rows().forEach(write));
  }

  public ReportExport.PdfData pdfData(final DemographicReportResponse data) {
    final var filters = new LinkedHashMap<String, Object>();
    filters.put("Ciclo lectivo", data.year());
    filters.put("Desde", data.startDate());
    filters.put("Hasta", data.endDate());
    filters.put("Trayecto", data.trainingPath());
    filters.put("Nivel", data.level());
    if (!data.ageRanges().isEmpty()) {
      filters.put("Rangos de edad", data.ageRanges().replace(",", ", ").replace("-", "–"));
    }

    final var rows =
        data.groups().stream()
            .flatMap(
                group ->
                    group.counts().stream()
                        .map(row -> List.<Object>of(group.title(), row.label(), row.students())))
            .toList();
    final var report =
        new ReportExport(
            "Demografía",
            "demografia-" + data.year(),
            LocalDateTime.ofInstant(data.asOf(), ZoneOffset.UTC),
            filters,
            List.of("Dimensión", "Categoría", "Estudiantes"),
            rows.size());
    return new ReportExport.PdfData(report, rows);
  }
}
