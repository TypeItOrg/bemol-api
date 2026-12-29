package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportEnrollmentResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ReportSelectedClassResponse;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

final class InstrumentExportRows {
  static final List<String> SUMMARY =
      List.of("Instrumento", "Estudiantes en curso", "Total del ciclo");
  static final List<String> CLASSES =
      List.of("Curso", "Clase", "Docentes", "Estudiantes", "Horarios", "Cupos vacantes");
  static final List<String> ROSTER =
      List.of(
          "Estudiante", "Espacio y clase", "Plan de estudios", "Nivel", "Horarios", "Situación");
  static final List<String> TEACHER_CLASSES =
      List.of("Curso", "Clase", "Docentes", "Estudiantes", "Horarios");

  private static final Locale SPANISH = Locale.forLanguageTag("es-AR");
  private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE", SPANISH);
  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

  private InstrumentExportRows() {}

  static List<Object> summary(final InstrumentEnrollmentCountResponse row) {
    return List.of(row.instrumentName(), row.enrolledStudents(), row.totalStudents());
  }

  static List<Object> courseClass(final InstrumentReportClassResponse row) {
    final var cells = new ArrayList<>(teacherClass(row));
    final var vacancies =
        row.days().stream().map(day -> vacancies(day, row.days().size() > 1)).toList();
    cells.add(vacancies.isEmpty() ? "Sin cupos vacantes" : String.join("\n\n", vacancies));
    return cells;
  }

  static List<Object> teacherClass(final InstrumentReportClassResponse row) {
    final var schedules =
        row.days().stream()
            .flatMap(
                day ->
                    day.schedules().stream()
                        .map(
                            schedule ->
                                day(day.dayOfWeek().name())
                                    + " "
                                    + hours(schedule.startTime(), schedule.endTime())))
            .toList();
    return List.of(
        row.academicSpaceName()
            + "\n"
            + plan(row.trainingPathName(), row.studyPlanName(), row.studyPlanVersion()),
        row.courseClassLabel().replaceFirst("^Clase ", ""),
        row.teachers().isEmpty() ? "Sin docentes asignados" : String.join("\n\n", row.teachers()),
        row.studentCount(),
        schedules.isEmpty() ? "Sin horarios" : String.join("\n\n", schedules));
  }

  static List<Object> roster(final InstrumentReportEnrollmentResponse row) {
    final var schedules =
        row.schedules().stream()
            .map(
                schedule ->
                    day(schedule.dayOfWeek())
                        + " "
                        + hours(schedule.startTime(), schedule.endTime())
                        + (schedule.releasedAt() == null ? "" : " · Liberado"))
            .toList();
    final var situation =
        row.status() == CourseEnrollmentStatus.COMPLETED
            ? result(row.academicStatus())
            : status(row.status());

    return List.of(
        row.studentName(),
        row.academicSpaceName() + "\n" + row.courseClassLabel(),
        plan(row.trainingPathName(), row.studyPlanName(), row.studyPlanVersion()),
        row.academicLevelName() == null ? "Sin nivel" : row.academicLevelName(),
        schedules.isEmpty() ? "Sin horarios" : String.join("\n\n", schedules),
        situation);
  }

  static String selectedClass(final @Nullable ReportSelectedClassResponse selected) {
    return selected == null
        ? "Todas"
        : selected.academicSpaceName() + " · " + selected.courseClassLabel();
  }

  static String status(final CourseEnrollmentStatus status) {
    return switch (status) {
      case ENROLLED -> "En curso";
      case COMPLETED -> "Finalizada";
      case WITHDRAWN -> "Baja voluntaria";
      case ADMINISTRATIVELY_WITHDRAWN -> "Baja administrativa";
    };
  }

  static String result(final AcademicEnrollmentStatus status) {
    return switch (status) {
      case IN_PROGRESS -> "En curso";
      case PENDING_RESULT -> "Pendiente de resultado";
      case REGULARIZED -> "Regularizado";
      case PROMOTED -> "Promocionado";
      case PASSED -> "Aprobado";
      case FAILED -> "Desaprobado";
      case NOT_APPLICABLE -> "Sin efecto";
    };
  }

  private static String vacancies(
      final InstrumentReportClassResponse.Day day, final boolean severalDays) {
    final var available =
        day.capacity() == null || day.remaining() == null
            ? "Cupo indefinido"
            : day.remaining() + " de " + day.capacity();
    return available
        + "\n"
        + (severalDays ? day(day.dayOfWeek().name()) + " · " : "")
        + day.occupied()
        + (day.occupied() == 1 ? " ocupado" : " ocupados");
  }

  private static String plan(final String path, final String plan, final int version) {
    return plan(plan.contains(path) ? plan : path + " · " + plan, version);
  }

  static String plan(final String name, final int version) {
    return version <= 1 ? name : name + " · Versión " + version;
  }

  private static String day(final String day) {
    final var value = DAY.format(java.time.DayOfWeek.valueOf(day));
    return value.substring(0, 1).toUpperCase(SPANISH) + value.substring(1);
  }

  private static String hours(final LocalTime start, final LocalTime end) {
    return start.format(TIME) + "–" + end.format(TIME);
  }
}
