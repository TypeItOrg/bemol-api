package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicLevelNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.StudyPlanNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicLevelRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.StudyPlanRepository;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportWorkbookWriter;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.InstrumentReportExportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceResultQuery;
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
public class SpaceResultExportUseCase {
  private static final int BATCH = 100;
  private static final int PDF_LIMIT = 5000;

  private final SpaceResultUseCase reports;
  private final InstrumentExportMetadata metadata;
  private final StudyPlanRepository plans;
  private final AcademicLevelRepository levels;
  private final ReportWorkbookWriter workbook;
  private final Clock clock;

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ReportExport.PdfData pdf(final UUID institutionId, final SpaceResultQuery query) {
    final var data = data(institutionId, query);
    if (data.report().totalRows() > PDF_LIMIT) {
      throw new InstrumentReportExportException(EnrollmentMessages.REPORT_PDF_ROW_LIMIT);
    }
    final var rows = new ArrayList<List<Object>>();
    data.readRows().accept(rows::add);
    return new ReportExport.PdfData(data.report(), rows);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ReportExport.Workbook xlsx(final UUID institutionId, final SpaceResultQuery query) {
    final var data = data(institutionId, query);
    if (data.report().totalRows() > ReportWorkbookWriter.MAX_ROWS) {
      throw new InstrumentReportExportException(EnrollmentMessages.REPORT_EXCEL_ROW_LIMIT);
    }
    return workbook.write(data.report(), data.readRows());
  }

  private Source data(final UUID institutionId, final SpaceResultQuery query) {
    final var cutoff = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    if (query.category() == null && query.spaceId() == null) {
      return summary(institutionId, query, cutoff);
    }
    return roster(institutionId, query, cutoff);
  }

  private Source summary(
      final UUID institutionId, final SpaceResultQuery query, final LocalDateTime cutoff) {
    final var first = reports.summary(institutionId, query, PageRequest.of(0, BATCH));
    final var filters = filters(institutionId, query);
    if (query.search() != null && !query.search().isBlank()) {
      filters.put("Búsqueda", query.search().strip());
    }
    filters.put("Orden", "Aprobados descendente, espacio y trayecto");
    return source(
        "Resultados por espacio curricular",
        "resultados",
        cutoff,
        filters,
        List.of("Espacio", "Plan", "Trayecto", "Nivel", "Regularizados", "Aprobados"),
        first,
        page -> reports.summary(institutionId, query, page),
        row ->
            List.of(
                row.name(),
                planLabel(row.studyPlanName(), row.studyPlanVersion()),
                row.trainingPathName(),
                row.academicLevelName() == null ? "Sin nivel" : row.academicLevelName(),
                row.regularizedCount(),
                row.count()));
  }

  private Source roster(
      final UUID institutionId, final SpaceResultQuery query, final LocalDateTime cutoff) {
    final var first = reports.roster(institutionId, query, PageRequest.of(0, BATCH));
    final var filters = filters(institutionId, query);
    final var space = first.space();
    filters.put("Espacio", space.name());
    filters.put("Plan del espacio", planLabel(space.studyPlanName(), space.studyPlanVersion()));
    filters.put("Trayecto del espacio", space.trainingPathName());
    filters.put(
        "Nivel del espacio",
        space.academicLevelName() == null ? "Sin nivel" : space.academicLevelName());
    filters.put(
        "Resultado",
        first.category() == SpaceResultCategory.APPROVED
            ? "Aprobados (incluye promocionados)"
            : "Regularizados");
    filters.put("Orden", "Apellido y nombre");
    return source(
        "Resultados por espacio curricular · Nómina",
        "resultados-nomina",
        cutoff,
        filters,
        List.of("Apellido", "Nombre", "Resultado"),
        first.students(),
        page -> reports.roster(institutionId, query, page).students(),
        row ->
            List.of(
                row.lastName(),
                row.firstName(),
                InstrumentExportRows.result(row.academicStatus())));
  }

  private Map<String, Object> filters(final UUID institutionId, final SpaceResultQuery query) {
    final var filters =
        metadata.period(institutionId, query.academicYearId(), query.trainingPathId());
    if (query.studyPlanId() != null) {
      final var plan =
          plans
              .findByIdAndInstitution_Id(query.studyPlanId(), institutionId)
              .orElseThrow(StudyPlanNotFoundException::new);
      filters.put("Plan", planLabel(plan.getName(), plan.getVersionNumber()));
    }
    if (query.levelId() != null) {
      final var level =
          levels
              .findByIdAndStudyPlan_Institution_Id(query.levelId(), institutionId)
              .orElseThrow(AcademicLevelNotFoundException::new);
      filters.put("Nivel", level.getName());
    }
    return filters;
  }

  private static String planLabel(final String name, final int version) {
    return name + " · v" + version;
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

  private record Source(ReportExport report, Consumer<Consumer<List<Object>>> readRows) {}
}
