package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.common.time.BusinessDateProvider.BUSINESS_ZONE;

import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportExport;
import ar.edu.utn.frvm.typeit.bemol_api.common.export.ReportWorkbookWriter;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.InstrumentReportExportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportResponse.Association;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportResponse.Row;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.RecordedSex;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ApplicationReportExportUseCase {
  private static final int BATCH = 100;
  private static final int PDF_LIMIT = 5000;
  private static final String UNKNOWN = "No informado";
  private static final List<String> XLSX_COLUMNS =
      List.of(
          "Apellido",
          "Nombre",
          "DNI",
          "Edad",
          "Sexo",
          "Nacionalidad",
          "Secundario completo",
          "Trayecto",
          "Nivel y espacio",
          "Turno preferido",
          "Autorización de imagen y voz",
          "Estado");
  private static final List<String> PDF_COLUMNS =
      List.of(
          "Postulante",
          "Datos personales",
          "Inscripción",
          "Turno y autorización",
          "Espacios curriculares");

  private final ApplicationReportUseCase applications;
  private final ReportWorkbookWriter workbook;
  private final ReportPdfDataFactory pdfData;

  public ReportExport.PdfData pdf(final UUID institutionId, final ApplicationReportQuery query) {
    final var source =
        source(
            institutionId,
            query,
            PDF_COLUMNS,
            ApplicationReportExportUseCase::pdfCells,
            PDF_LIMIT,
            EnrollmentMessages.REPORT_PDF_ROW_LIMIT);
    final var rows = new ArrayList<List<Object>>();
    source.read().accept(rows::add);
    return pdfData.create(institutionId, source.report(), rows);
  }

  public ReportExport.Workbook xlsx(final UUID institutionId, final ApplicationReportQuery query) {
    final var source =
        source(
            institutionId,
            query,
            XLSX_COLUMNS,
            ApplicationReportExportUseCase::xlsxCells,
            ReportWorkbookWriter.MAX_ROWS,
            EnrollmentMessages.REPORT_EXCEL_ROW_LIMIT);
    return workbook.write(
        source.report(), List.of(24, 24, 14, 15, 16, 24, 22, 28, 68, 21, 29, 25), source.read());
  }

  private Source source(
      final UUID institutionId,
      final ApplicationReportQuery query,
      final List<String> columns,
      final Function<Row, List<Object>> cells,
      final int limit,
      final String limitError) {
    final var first = applications.report(institutionId, query, PageRequest.of(0, BATCH));
    final var page = first.applications();
    if (page.totalItems() > limit) {
      throw new InstrumentReportExportException(limitError);
    }
    final var frozen =
        new ApplicationReportQuery(
            query.academicYearId(),
            query.trainingPathId(),
            query.levelId(),
            query.applicationStatus(),
            first.asOf());
    final var filters = new LinkedHashMap<String, Object>();
    filters.put("Ciclo lectivo", first.year());
    filters.put("Edad al", first.ageDate());
    filters.put("Hasta", first.asOf().atZone(BUSINESS_ZONE).toLocalDate());
    filters.put("Trayecto", first.trainingPath());
    filters.put("Nivel", first.level());
    filters.put(
        "Estado", query.applicationStatus() == null ? "Todos" : status(query.applicationStatus()));

    final var report =
        new ReportExport(
            "Inscripciones detalladas",
            "inscripciones-" + first.year(),
            LocalDateTime.ofInstant(first.asOf(), ZoneOffset.UTC),
            filters,
            columns,
            page.totalItems());
    return new Source(
        report,
        write -> {
          page.items().forEach(row -> write.accept(cells.apply(row)));
          for (int index = 1; index < page.totalPages(); index++) {
            applications
                .report(institutionId, frozen, PageRequest.of(index, BATCH))
                .applications()
                .items()
                .forEach(row -> write.accept(cells.apply(row)));
          }
        });
  }

  private static List<Object> xlsxCells(final Row row) {
    return List.of(
        row.lastName(),
        row.firstName(),
        row.documentNumber(),
        orUnknown(row.age()),
        sex(row.recordedSex()),
        orUnknown(row.nationality()),
        answer(row.secondaryCompleted()),
        row.trainingPath(),
        associations(row),
        orUnknown(row.preferredShift()),
        answer(row.mediaConsent()),
        status(row.status()));
  }

  private static List<Object> pdfCells(final Row row) {
    return List.of(
        row.lastName() + ", " + row.firstName() + "\nDNI " + row.documentNumber(),
        "Edad: "
            + orUnknown(row.age())
            + "\nSexo: "
            + sex(row.recordedSex())
            + "\nNacionalidad: "
            + orUnknown(row.nationality())
            + "\nSecundario completo: "
            + answer(row.secondaryCompleted()),
        row.trainingPath() + "\n" + status(row.status()),
        "Turno preferido: "
            + orUnknown(row.preferredShift())
            + "\nImagen y voz: "
            + answer(row.mediaConsent()),
        spaces(row));
  }

  private static String associations(final Row row) {
    if (row.associations().isEmpty()) {
      return "Sin espacios asociados";
    }
    return row.associations().stream()
        .map(
            entry ->
                spaceWithLevel(entry)
                    + " ("
                    + entry.planName()
                    + " · v"
                    + entry.planVersion()
                    + ")")
        .collect(Collectors.joining("\n\n"));
  }

  private static String spaces(final Row row) {
    if (row.associations().isEmpty()) {
      return "Sin espacios asociados";
    }

    final var groups =
        row.associations().stream()
            .collect(
                Collectors.groupingBy(
                    entry -> planLabel(row.trainingPath(), entry),
                    LinkedHashMap::new,
                    Collectors.mapping(
                        ApplicationReportExportUseCase::spaceWithLevel, Collectors.joining("\n"))));
    return groups.entrySet().stream()
        .map(group -> group.getKey() + "\n" + group.getValue())
        .collect(Collectors.joining("\n\n"));
  }

  private static String planLabel(final String path, final Association entry) {
    final var name = entry.planName();
    final var label = name.contains(path) ? name : path + " · " + name;
    return entry.planVersion() > 1 ? label + " · Versión " + entry.planVersion() : label;
  }

  private static String spaceWithLevel(final Association entry) {
    return (entry.levelName() == null ? "Sin nivel" : entry.levelName())
        + " · "
        + entry.spaceName()
        + (entry.instrumentName() == null ? "" : " · " + entry.instrumentName());
  }

  private static Object orUnknown(final @Nullable Object value) {
    return value == null ? UNKNOWN : value;
  }

  private static String answer(final @Nullable Boolean value) {
    if (value == null) {
      return UNKNOWN;
    }
    return value ? "Sí" : "No";
  }

  private static String sex(final @Nullable RecordedSex value) {
    if (value == null) {
      return UNKNOWN;
    }
    return value == RecordedSex.MALE ? "Hombre" : "Mujer";
  }

  private static String status(final EnrollmentApplicationStatus status) {
    return switch (status) {
      case SUBMITTED -> "Enviada";
      case PROVISIONALLY_APPROVED -> "Admitida provisoriamente";
      case APPROVED -> "Confirmada definitivamente";
      case REJECTED -> "Rechazada";
      case DRAFT -> "Borrador";
      case CANCELLED -> "Cancelada";
    };
  }

  private record Source(ReportExport report, Consumer<Consumer<List<Object>>> read) {}
}
