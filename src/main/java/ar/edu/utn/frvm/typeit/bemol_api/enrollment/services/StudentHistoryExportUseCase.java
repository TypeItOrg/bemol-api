package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportWorkbookWriter;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.InstrumentReportExportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryOption.Kind;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryResponse.Achievement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class StudentHistoryExportUseCase {
  private static final int BATCH = 100;
  private static final int PDF_LIMIT = 5000;

  private final StudentHistoryUseCase history;
  private final ReportWorkbookWriter workbook;
  private final ReportPdfDataFactory pdfData;
  private final Clock clock;

  public ReportExport.PdfData pdf(final UUID institutionId, final StudentHistoryQuery query) {
    final var source = source(institutionId, query);
    if (source.report().totalRows() > PDF_LIMIT) {
      throw new InstrumentReportExportException(EnrollmentMessages.REPORT_PDF_ROW_LIMIT);
    }
    final var rows = new ArrayList<List<Object>>();
    source.readRows().accept(rows::add);
    return pdfData.create(institutionId, source.report(), rows);
  }

  public ReportExport.Workbook xlsx(final UUID institutionId, final StudentHistoryQuery query) {
    final var source = source(institutionId, query);
    if (source.report().totalRows() > ReportWorkbookWriter.MAX_ROWS) {
      throw new InstrumentReportExportException(EnrollmentMessages.REPORT_EXCEL_ROW_LIMIT);
    }
    return workbook.write(source.report(), source.readRows());
  }

  private Source source(final UUID institutionId, final StudentHistoryQuery query) {
    final var first = history.report(institutionId, query, PageRequest.of(0, BATCH));
    final var student = first.student();
    final Map<String, Object> filters = new LinkedHashMap<>();
    filters.put("Estudiante", student.lastName() + ", " + student.firstName());
    if (student.fileNumber() != null) {
      filters.put("Legajo", student.fileNumber());
    }
    addFilter(filters, "Trayecto", institutionId, query, Kind.PATH, query.trainingPathId());
    addFilter(filters, "Plan", institutionId, query, Kind.PLAN, query.studyPlanId());
    addFilter(filters, "Nivel", institutionId, query, Kind.LEVEL, query.levelId());
    addFilter(filters, "Ciclo del logro", institutionId, query, Kind.YEAR, query.academicYearId());
    if (query.academicStatus() != null) {
      filters.put("Resultado", InstrumentExportRows.result(query.academicStatus()));
    }

    final var report =
        new ReportExport(
            "Trayectoria académica",
            "trayectoria",
            LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC),
            filters,
            List.of("Espacio", "Plan", "Trayecto", "Nivel", "Ciclo del logro", "Resultado"),
            first.achievements().totalItems());
    return new Source(
        report,
        write -> {
          first.achievements().items().forEach(row -> write.accept(cells(row)));
          for (int page = 1; page < first.achievements().totalPages(); page++) {
            history
                .report(institutionId, query, PageRequest.of(page, BATCH))
                .achievements()
                .items()
                .forEach(row -> write.accept(cells(row)));
          }
        });
  }

  private void addFilter(
      final Map<String, Object> filters,
      final String label,
      final UUID institutionId,
      final StudentHistoryQuery query,
      final Kind kind,
      final @Nullable UUID id) {
    if (id != null) {
      final var options =
          history.options(institutionId, query, kind, id, null, PageRequest.of(0, 1));
      filters.put(
          label,
          options.items().isEmpty() ? "Sin coincidencias" : options.items().getFirst().name());
    }
  }

  private static List<Object> cells(final Achievement row) {
    return List.of(
        row.spaceName(),
        InstrumentExportRows.plan(row.studyPlanName(), row.studyPlanVersion()),
        row.trainingPathName(),
        row.academicLevelName() == null ? "Sin nivel" : row.academicLevelName(),
        row.academicYear(),
        InstrumentExportRows.result(row.academicStatus()));
  }

  private record Source(ReportExport report, Consumer<Consumer<List<Object>>> readRows) {}
}
