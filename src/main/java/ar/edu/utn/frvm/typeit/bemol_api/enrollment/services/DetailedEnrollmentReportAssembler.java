package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentApplicationRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentCourseRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentRowResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentSpaceResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

final class DetailedEnrollmentReportAssembler {
  static final String NOT_INFORMED = "No informado";

  private static final Comparator<DetailedEnrollmentApplicationRow> APPLICATION_ORDER =
      Comparator.comparing(
              DetailedEnrollmentApplicationRow::lastName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(DetailedEnrollmentApplicationRow::firstName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(DetailedEnrollmentApplicationRow::documentNumber)
          .thenComparing(DetailedEnrollmentApplicationRow::applicationId);

  private static final Comparator<DetailedEnrollmentCourseRow> COURSE_ORDER =
      Comparator.comparing(
              DetailedEnrollmentCourseRow::academicLevelOrder,
              Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(
              DetailedEnrollmentCourseRow::academicSpaceName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(DetailedEnrollmentCourseRow::courseId);

  private DetailedEnrollmentReportAssembler() {}

  static List<DetailedEnrollmentRowResponse> assemble(
      final List<DetailedEnrollmentApplicationRow> applications,
      final List<DetailedEnrollmentCourseRow> courses,
      final LocalDate reportDate) {
    final Map<UUID, List<DetailedEnrollmentCourseRow>> coursesByApplication = new HashMap<>();
    for (final var course : courses) {
      coursesByApplication
          .computeIfAbsent(course.applicationId(), ignored -> new ArrayList<>())
          .add(course);
    }

    return applications.stream()
        .sorted(APPLICATION_ORDER)
        .map(
            app -> {
              final var appCourses =
                  coursesByApplication.getOrDefault(app.applicationId(), List.of()).stream()
                      .sorted(COURSE_ORDER)
                      .toList();
              return toRowResponse(app, appCourses, reportDate);
            })
        .toList();
  }

  private static DetailedEnrollmentRowResponse toRowResponse(
      final DetailedEnrollmentApplicationRow app,
      final List<DetailedEnrollmentCourseRow> appCourses,
      final LocalDate reportDate) {
    final Set<String> levels = new LinkedHashSet<>();
    final List<DetailedEnrollmentSpaceResponse> spaces = new ArrayList<>(appCourses.size());

    for (final var course : appCourses) {
      if (course.academicLevelName() != null && !course.academicLevelName().isBlank()) {
        levels.add(course.academicLevelName());
      }
      spaces.add(
          new DetailedEnrollmentSpaceResponse(
              course.courseId(),
              course.academicSpaceName(),
              course.academicLevelName(),
              course.instrumentName(),
              course.courseStatus()));
    }

    return new DetailedEnrollmentRowResponse(
        app.applicationId(),
        app.status(),
        app.academicYear(),
        app.lastName() + ", " + app.firstName(),
        app.documentNumber(),
        computeAge(app.birthDate(), reportDate),
        app.sex(),
        resolveSexLabel(app.sex()),
        normalizeText(app.nationalityName()),
        resolveSecondaryStatus(
            app.educationLevel(), app.currentlyStudying(), app.secondaryCompleted()),
        app.trainingPathId(),
        app.trainingPathName(),
        List.copyOf(levels),
        normalizeText(app.preferredShift()),
        app.allowsImageUse(),
        resolvePhotoAndVoiceAuthorization(app.allowsImageUse()),
        spaces);
  }

  static @Nullable Integer computeAge(
      final @Nullable LocalDate birthDate, final LocalDate reportDate) {
    if (birthDate == null || birthDate.isAfter(reportDate)) {
      return null;
    }
    return Period.between(birthDate, reportDate).getYears();
  }

  static String resolveSexLabel(final @Nullable PersonSex sex) {
    return sex == null ? NOT_INFORMED : sex.getLabel();
  }

  static String resolvePhotoAndVoiceAuthorization(final @Nullable Boolean allowsImageUse) {
    if (allowsImageUse == null) {
      return NOT_INFORMED;
    }
    return allowsImageUse ? "Autoriza" : "No autoriza";
  }

  static String resolveSecondaryStatus(
      final @Nullable EducationLevel level,
      final @Nullable Boolean currentlyStudying,
      final @Nullable Boolean secondaryCompleted) {
    if (Boolean.TRUE.equals(secondaryCompleted)) {
      return "Secundario completo";
    }
    if (level == EducationLevel.SECONDARY && Boolean.TRUE.equals(currentlyStudying)) {
      return "Secundario en curso";
    }
    if (Boolean.FALSE.equals(secondaryCompleted)) {
      return "Secundario incompleto";
    }
    if (level == null) {
      return NOT_INFORMED;
    }
    return switch (level) {
      case NO_SCHOOLING -> "Sin escolaridad";
      case INITIAL -> "Nivel inicial";
      case PRIMARY -> "Primario";
      case SECONDARY -> "Secundario incompleto";
      case NON_UNIVERSITY_HIGHER -> "Superior no universitario";
      case UNIVERSITY -> "Universitario";
    };
  }

  private static String normalizeText(final @Nullable String value) {
    if (value == null || value.isBlank()) {
      return NOT_INFORMED;
    }
    return value.trim();
  }
}
