package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportWorkbookWriter;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.InstrumentReportExportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherStudentCountResponse;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
public class TeacherReportExportUseCase {
  private static final int BATCH = 100;
  private static final int PDF_LIMIT = 5000;

  private final TeacherReportUseCase reports;
  private final InstrumentExportMetadata metadata;
  private final ReportWorkbookWriter workbook;
  private final ReportPdfDataFactory pdfData;
  private final Clock clock;

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ReportExport.PdfData pdf(final UUID institutionId, final TeacherReportQuery query) {
    final var source = source(institutionId, query);
    if (source.report().totalRows() > PDF_LIMIT) {
      throw invalid(EnrollmentMessages.REPORT_PDF_ROW_LIMIT);
    }
    final var rows = new ArrayList<List<Object>>();
    source.readRows().accept(rows::add);
    return pdfData.create(institutionId, source.report(), rows);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ReportExport.Workbook xlsx(final UUID institutionId, final TeacherReportQuery query) {
    final var source = source(institutionId, query);
    if (source.report().totalRows() > ReportWorkbookWriter.MAX_ROWS) {
      throw invalid(EnrollmentMessages.REPORT_EXCEL_ROW_LIMIT);
    }
    return workbook.write(source.report(), source.readRows());
  }

  private Source source(final UUID institutionId, final TeacherReportQuery query) {
    final var view = query.view();
    final boolean rosterFiltered =
        query.classId() != null || query.status() != null || query.academicStatus() != null;
    if (view == null
        || (view != TeacherReportQuery.View.ROSTER && rosterFiltered)
        || (view != TeacherReportQuery.View.SUMMARY
            && (query.teacherId() == null || query.search() != null))) {
      throw invalid(EnrollmentMessages.REPORT_EXPORT_FILTERS_INVALID);
    }
    final var cutoff = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    return switch (view) {
      case SUMMARY -> {
        final var first = reports.summary(institutionId, query, PageRequest.of(0, BATCH));
        final var filters =
            metadata.period(institutionId, query.academicYearId(), query.trainingPathId());
        if (query.search() != null && !query.search().isBlank()) {
          filters.put("Búsqueda", query.search().strip());
        }
        filters.put("Orden", "Cantidad de estudiantes descendente");
        yield source(
            "Docentes",
            "docentes",
            cutoff,
            filters,
            List.of("Docente", "Estudiantes"),
            first,
            page -> reports.summary(institutionId, query, page),
            row -> List.of(name(row), row.count()));
      }
      case CLASSES -> {
        final var first = reports.classes(institutionId, query, PageRequest.of(0, BATCH));
        final var teacher =
            reports.summary(institutionId, query, PageRequest.of(0, 1)).items().stream()
                .findFirst()
                .orElseThrow(ScopedResourceNotFoundException::new);
        final var filters = teacherFilters(institutionId, query, teacher);
        filters.put("Orden", "Espacio curricular y clase");
        yield source(
            "Clases por docente",
            "docentes-clases",
            cutoff,
            filters,
            InstrumentExportRows.TEACHER_CLASSES,
            first,
            page -> reports.classes(institutionId, query, page),
            InstrumentExportRows::teacherClass);
      }
      case ROSTER -> {
        final var first = reports.roster(institutionId, query, PageRequest.of(0, BATCH));
        final var filters = teacherFilters(institutionId, query, first.teacher());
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
        yield source(
            "Nómina por docente",
            "docentes-nomina",
            cutoff,
            filters,
            InstrumentExportRows.ROSTER,
            first.enrollments(),
            page -> reports.roster(institutionId, query, page).enrollments(),
            InstrumentExportRows::roster);
      }
    };
  }

  private Map<String, Object> teacherFilters(
      final UUID institutionId,
      final TeacherReportQuery query,
      final TeacherStudentCountResponse teacher) {
    final var filters =
        metadata.period(institutionId, query.academicYearId(), query.trainingPathId());
    filters.put("Docente", name(teacher));
    return filters;
  }

  private <T> Source source(
      final String title,
      final String filename,
      final LocalDateTime cutoff,
      final Map<String, Object> filters,
      final List<String> columns,
      final PaginatedResponse<T> first,
      final Function<PageRequest, PaginatedResponse<T>> fetch,
      final Function<T, List<Object>> cells) {
    final var report =
        new ReportExport(
            title,
            filename + "-" + filters.get("Ciclo lectivo"),
            cutoff,
            filters,
            columns,
            first.totalItems());
    return new Source(
        report,
        write -> {
          first.items().forEach(row -> write.accept(cells.apply(row)));
          for (int page = 1; page < first.totalPages(); page++) {
            fetch
                .apply(PageRequest.of(page, BATCH))
                .items()
                .forEach(row -> write.accept(cells.apply(row)));
          }
        });
  }

  private String name(final TeacherStudentCountResponse teacher) {
    return teacher.firstName() + " " + teacher.lastName();
  }

  private InstrumentReportExportException invalid(final String message) {
    return new InstrumentReportExportException(message);
  }

  private record Source(ReportExport report, Consumer<Consumer<List<Object>>> readRows) {}
}
