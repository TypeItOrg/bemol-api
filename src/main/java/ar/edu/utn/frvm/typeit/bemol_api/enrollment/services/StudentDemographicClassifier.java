package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PersonEducationFallbackRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicEnrollmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

final class StudentDemographicClassifier {
  static final String NOT_INFORMED_KEY = "NOT_INFORMED";
  static final String NOT_INFORMED_LABEL = "No informado";

  static final List<BucketSpec> AGE_BUCKETS =
      List.of(
          new BucketSpec("UNDER_12", "Menores de 12 años"),
          new BucketSpec("AGE_12_14", "12 a 14 años"),
          new BucketSpec("AGE_15_17", "15 a 17 años"),
          new BucketSpec("AGE_18_24", "18 a 24 años"),
          new BucketSpec("AGE_25_29", "25 a 29 años"),
          new BucketSpec("AGE_30_39", "30 a 39 años"),
          new BucketSpec("AGE_40_PLUS", "40 años o más"),
          new BucketSpec(NOT_INFORMED_KEY, NOT_INFORMED_LABEL));

  private StudentDemographicClassifier() {}

  static String sexLabel(final String key) {
    if (NOT_INFORMED_KEY.equals(key)) {
      return NOT_INFORMED_LABEL;
    }
    return PersonSex.valueOf(key).getLabel();
  }

  static String normalizeLabel(final @Nullable String value) {
    if (value == null || value.isBlank()) {
      return NOT_INFORMED_LABEL;
    }
    return value.trim();
  }

  static boolean isArgentinian(final String nationality) {
    final String normalized =
        Normalizer.normalize(nationality, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT);
    return normalized.equals("argentina")
        || normalized.equals("argentino")
        || normalized.equals("argentina/o");
  }

  static SecondaryOutcome resolveSecondary(
      final StudentDemographicEnrollmentRow row, final @Nullable PersonEducationFallbackRow fb) {
    final EducationLevel fallbackLevel = fb == null ? null : fb.educationLevel();
    final Boolean fallbackStudying = fb == null ? null : fb.currentlyStudying();
    final Boolean fallbackCompleted = fb == null ? null : fb.secondaryCompleted();

    final EducationLevel level =
        row.appEducationLevel() != null ? row.appEducationLevel() : fallbackLevel;
    final Boolean studying =
        row.appCurrentlyStudying() != null ? row.appCurrentlyStudying() : fallbackStudying;
    final Boolean completed =
        row.appSecondaryCompleted() != null ? row.appSecondaryCompleted() : fallbackCompleted;

    if (Boolean.TRUE.equals(completed)) {
      return new SecondaryOutcome("Secundario completo", true);
    }
    if (level == EducationLevel.SECONDARY && Boolean.TRUE.equals(studying)) {
      return new SecondaryOutcome("Secundario en curso", false);
    }
    if (Boolean.FALSE.equals(completed)) {
      return new SecondaryOutcome("Secundario incompleto", false);
    }
    if (level == null) {
      return new SecondaryOutcome(NOT_INFORMED_LABEL, false);
    }
    final String label =
        switch (level) {
          case NO_SCHOOLING -> "Sin escolaridad";
          case INITIAL -> "Nivel inicial";
          case PRIMARY -> "Primario";
          case SECONDARY -> "Secundario incompleto";
          case NON_UNIVERSITY_HIGHER -> "Superior no universitario";
          case UNIVERSITY -> "Universitario";
        };
    return new SecondaryOutcome(label, false);
  }

  static String resolveAgeBucket(
      final @Nullable LocalDate birthDate, final LocalDate referenceDate) {
    if (birthDate == null || birthDate.isAfter(referenceDate)) {
      return NOT_INFORMED_KEY;
    }
    final int age = Period.between(birthDate, referenceDate).getYears();
    if (age < 12) {
      return "UNDER_12";
    }
    if (age <= 14) {
      return "AGE_12_14";
    }
    if (age <= 17) {
      return "AGE_15_17";
    }
    if (age <= 24) {
      return "AGE_18_24";
    }
    if (age <= 29) {
      return "AGE_25_29";
    }
    if (age <= 39) {
      return "AGE_30_39";
    }
    return "AGE_40_PLUS";
  }

  record BucketSpec(String key, String label) {}

  record SecondaryOutcome(String label, boolean completed) {}
}
