package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportWorkbookWriter;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.InstrumentReportExportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentExportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportClassResponse;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InstrumentReportExportUseCase {
  private static final int BATCH_SIZE = 100;
  private static final int MAX_PDF_ROWS = 5000;

  private final InstrumentReportUseCase reports;
  private final InstrumentExportMetadata metadata;
  private final ReportWorkbookWriter workbook;
  private final ReportPdfDataFactory pdfData;
  private final Clock clock;

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ReportExport.PdfData pdfData(final UUID institutionId, final InstrumentExportQuery query) {
    final var source = source(institutionId, query);
    if (source.report().totalRows() > MAX_PDF_ROWS) {
      throw new InstrumentReportExportException(EnrollmentMessages.REPORT_PDF_ROW_LIMIT);
    }

    final var rows = new ArrayList<List<Object>>();
    source.readRows().accept(rows::add);
    return pdfData.create(institutionId, source.report(), rows);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ReportExport.Workbook xlsx(final UUID institutionId, final InstrumentExportQuery query) {
    final var source = source(institutionId, query);
    if (source.report().totalRows() > ReportWorkbookWriter.MAX_ROWS) {
      throw new InstrumentReportExportException(EnrollmentMessages.REPORT_EXCEL_ROW_LIMIT);
    }

    return workbook.write(source.report(), source.readRows());
  }

  private Source source(final UUID institutionId, final InstrumentExportQuery query) {
    validate(query);

    final var cutoff = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    return switch (query.view()) {
      case SUMMARY -> summary(institutionId, query, cutoff);
      case CLASSES -> classes(institutionId, query, cutoff);
      case ROSTER -> roster(institutionId, query, cutoff);
    };
  }

  private Source summary(
      final UUID institutionId, final InstrumentExportQuery query, final LocalDateTime cutoff) {
    final Function<PageRequest, PaginatedResponse<InstrumentEnrollmentCountResponse>> fetch =
        page ->
            reports.list(
                institutionId,
                query.academicYearId(),
                query.trainingPathId(),
                query.instrumentId(),
                query.search(),
                page);
    final var first = fetch.apply(PageRequest.of(0, BATCH_SIZE));
    final var filters =
        metadata.period(institutionId, query.academicYearId(), query.trainingPathId());
    if (query.instrumentId() != null) {
      filters.put(
          "Instrumento",
          first.items().isEmpty()
              ? selectedInstrument(institutionId, query).instrumentName()
              : first.items().getFirst().instrumentName());
    }
    if (query.search() != null && !query.search().isBlank()) {
      filters.put("Búsqueda", query.search().strip());
    }
    filters.put("Orden", "Total del ciclo descendente, instrumento ascendente");

    return new Source(
        report(
            "Instrumentos",
            "instrumentos",
            cutoff,
            filters,
            InstrumentExportRows.SUMMARY,
            first.totalItems()),
        rows(first, fetch, InstrumentExportRows::summary));
  }

  private Source classes(
      final UUID institutionId, final InstrumentExportQuery query, final LocalDateTime cutoff) {
    final var instrument = selectedInstrument(institutionId, query);
    final var instrumentId = Objects.requireNonNull(query.instrumentId());
    final Function<PageRequest, PaginatedResponse<InstrumentReportClassResponse>> fetch =
        page ->
            reports.classes(
                institutionId, query.academicYearId(), query.trainingPathId(), instrumentId, page);
    final var first = fetch.apply(PageRequest.of(0, BATCH_SIZE));
    final var filters = metadata.detailFilters(institutionId, query, instrument);
    filters.put("Orden", "Espacio curricular y número de clase");

    return new Source(
        report(
            "Clases y disponibilidad por instrumento",
            "instrumentos-clases",
            cutoff,
            filters,
            InstrumentExportRows.CLASSES,
            first.totalItems()),
        rows(first, fetch, InstrumentExportRows::courseClass));
  }

  private Source roster(
      final UUID institutionId, final InstrumentExportQuery query, final LocalDateTime cutoff) {
    final var instrumentId = Objects.requireNonNull(query.instrumentId());
    final var first =
        reports.detail(
            institutionId,
            query.academicYearId(),
            query.trainingPathId(),
            instrumentId,
            query.classId(),
            query.status(),
            query.academicStatus(),
            PageRequest.of(0, BATCH_SIZE));
    final var filters = metadata.detailFilters(institutionId, query, first.instrument());
    filters.put("Clase", InstrumentExportRows.selectedClass(first.selectedClass()));
    filters.put(
        "Estado",
        query.status() == null
            ? "Matrícula efectiva"
            : InstrumentExportRows.status(query.status()));
    filters.put(
        "Resultado",
        query.academicStatus() == null
            ? "Todos"
            : InstrumentExportRows.result(query.academicStatus()));
    filters.put("Orden", "Fecha de matrícula descendente");

    return new Source(
        report(
            "Nómina por instrumento",
            "instrumentos-nomina",
            cutoff,
            filters,
            InstrumentExportRows.ROSTER,
            first.enrollments().totalItems()),
        rows(
            first.enrollments(),
            page ->
                reports
                    .detail(
                        institutionId,
                        query.academicYearId(),
                        query.trainingPathId(),
                        instrumentId,
                        query.classId(),
                        query.status(),
                        query.academicStatus(),
                        page)
                    .enrollments(),
            InstrumentExportRows::roster));
  }

  private InstrumentEnrollmentCountResponse selectedInstrument(
      final UUID institutionId, final InstrumentExportQuery query) {
    return reports.instrument(
        institutionId,
        query.academicYearId(),
        query.trainingPathId(),
        Objects.requireNonNull(query.instrumentId()));
  }

  private ReportExport report(
      final String title,
      final String file,
      final LocalDateTime cutoff,
      final Map<String, Object> filters,
      final List<String> columns,
      final long totalRows) {
    return new ReportExport(
        title,
        file + "-" + filters.get("Ciclo lectivo"),
        cutoff,
        Collections.unmodifiableMap(filters),
        columns,
        totalRows);
  }

  private <T> Consumer<Consumer<List<Object>>> rows(
      final PaginatedResponse<T> first,
      final Function<PageRequest, PaginatedResponse<T>> fetch,
      final Function<T, List<Object>> map) {
    return write -> {
      first.items().forEach(row -> write.accept(map.apply(row)));
      for (int page = 1; page < first.totalPages(); page++) {
        fetch
            .apply(PageRequest.of(page, BATCH_SIZE))
            .items()
            .forEach(row -> write.accept(map.apply(row)));
      }
    };
  }

  private void validate(final InstrumentExportQuery query) {
    final boolean rosterFilters =
        query.classId() != null || query.status() != null || query.academicStatus() != null;
    if (query.view() != InstrumentExportQuery.View.ROSTER && rosterFilters
        || query.view() != InstrumentExportQuery.View.SUMMARY
            && (query.instrumentId() == null || query.search() != null)) {
      throw new InstrumentReportExportException(EnrollmentMessages.REPORT_EXPORT_FILTERS_INVALID);
    }
  }

  private record Source(ReportExport report, Consumer<Consumer<List<Object>>> readRows) {}
}
