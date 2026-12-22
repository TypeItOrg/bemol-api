package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.StudentDemographicClassifier.AGE_BUCKETS;
import static ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.StudentDemographicClassifier.NOT_INFORMED_KEY;
import static ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.StudentDemographicClassifier.NOT_INFORMED_LABEL;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicCountItemResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicHighlightsResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicLevelOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PersonEducationFallbackRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicEnrollmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class StudentDemographicReportAggregator {

  private StudentDemographicReportAggregator() {}

  static StudentDemographicReportResponse aggregate(
      final int academicYear,
      final LocalDate referenceDate,
      final List<StudentDemographicEnrollmentRow> rows,
      final List<PersonEducationFallbackRow> fallbackEducation,
      final List<DemographicLevelOptionResponse> availableLevels) {
    final Map<UUID, PersonEducationFallbackRow> fallbackByPerson = new HashMap<>();
    for (final var item : fallbackEducation) {
      fallbackByPerson.putIfAbsent(item.personId(), item);
    }

    final Map<UUID, StudentDemographicEnrollmentRow> uniqueStudents = new LinkedHashMap<>();
    final Map<String, LevelGroup> byLevel = new LinkedHashMap<>();

    for (final var row : rows) {
      uniqueStudents.merge(
          row.studentId(), row, (current, candidate) -> preferWithEducation(current, candidate));
      final String rawLevelName = row.academicLevelName();
      final String levelKey =
          rawLevelName == null || rawLevelName.isBlank() ? NOT_INFORMED_KEY : rawLevelName.trim();
      final String levelLabel = NOT_INFORMED_KEY.equals(levelKey) ? NOT_INFORMED_LABEL : levelKey;
      final Integer rawLevelOrder = row.academicLevelOrder();
      final int order = rawLevelOrder == null ? Integer.MAX_VALUE : rawLevelOrder;
      byLevel
          .computeIfAbsent(levelKey, ignored -> new LevelGroup(levelKey, levelLabel, order))
          .studentIds()
          .add(row.studentId());
    }

    final Map<String, Integer> sexCounts = new LinkedHashMap<>();
    for (final var sex : PersonSex.values()) {
      sexCounts.put(sex.name(), 0);
    }
    sexCounts.put(NOT_INFORMED_KEY, 0);

    final Map<String, Integer> ageCounts = new LinkedHashMap<>();
    for (final var spec : AGE_BUCKETS) {
      ageCounts.put(spec.key(), 0);
    }

    final Map<String, Integer> nationalityCounts = new HashMap<>();
    final Map<String, Integer> secondaryCounts = new HashMap<>();
    int maleCount = 0;
    int argentinianCount = 0;
    int secondaryCompletedCount = 0;

    for (final var student : uniqueStudents.values()) {
      final PersonSex sex = student.sex();
      final String sexKey = sex == null ? NOT_INFORMED_KEY : sex.name();
      increment(sexCounts, sexKey);
      if (sex == PersonSex.MALE) {
        maleCount++;
      }

      final String nationality =
          StudentDemographicClassifier.normalizeLabel(student.nationalityName());
      increment(nationalityCounts, nationality);
      if (StudentDemographicClassifier.isArgentinian(nationality)) {
        argentinianCount++;
      }

      final var secondary =
          StudentDemographicClassifier.resolveSecondary(
              student, fallbackByPerson.get(student.personId()));
      increment(secondaryCounts, secondary.label());
      if (secondary.completed()) {
        secondaryCompletedCount++;
      }

      final String ageKey =
          StudentDemographicClassifier.resolveAgeBucket(student.birthDate(), referenceDate);
      increment(ageCounts, ageKey);
    }

    final var levelItems =
        byLevel.values().stream()
            .sorted(
                Comparator.comparingInt((LevelGroup g) -> g.order())
                    .thenComparing(g -> g.label(), String.CASE_INSENSITIVE_ORDER))
            .map(g -> new DemographicCountItemResponse(g.key(), g.label(), g.studentIds().size()))
            .toList();

    final var sexItems =
        sexCounts.entrySet().stream()
            .filter(entry -> entry.getValue() > 0)
            .map(
                entry ->
                    new DemographicCountItemResponse(
                        entry.getKey(),
                        StudentDemographicClassifier.sexLabel(entry.getKey()),
                        entry.getValue()))
            .toList();

    final var ageItems =
        AGE_BUCKETS.stream()
            .filter(spec -> ageCounts.getOrDefault(spec.key(), 0) > 0)
            .map(
                spec ->
                    new DemographicCountItemResponse(
                        spec.key(), spec.label(), ageCounts.getOrDefault(spec.key(), 0)))
            .toList();

    return new StudentDemographicReportResponse(
        academicYear,
        referenceDate,
        uniqueStudents.size(),
        new DemographicHighlightsResponse(maleCount, argentinianCount, secondaryCompletedCount),
        levelItems,
        sexItems,
        sortDynamicCounts(nationalityCounts),
        sortDynamicCounts(secondaryCounts),
        ageItems,
        availableLevels);
  }

  private static StudentDemographicEnrollmentRow preferWithEducation(
      final StudentDemographicEnrollmentRow current,
      final StudentDemographicEnrollmentRow candidate) {
    final boolean currentHasEd =
        current.appEducationLevel() != null || current.appSecondaryCompleted() != null;
    final boolean candidateHasEd =
        candidate.appEducationLevel() != null || candidate.appSecondaryCompleted() != null;
    if (!currentHasEd && candidateHasEd) {
      return candidate;
    }
    return current;
  }

  private static void increment(final Map<String, Integer> counts, final String key) {
    counts.put(key, counts.getOrDefault(key, 0) + 1);
  }

  private static List<DemographicCountItemResponse> sortDynamicCounts(
      final Map<String, Integer> counts) {
    return counts.entrySet().stream()
        .sorted(
            Comparator.<Map.Entry<String, Integer>>comparingInt(
                    e -> NOT_INFORMED_LABEL.equals(e.getKey()) ? 1 : 0)
                .thenComparing(
                    Comparator.comparingInt((Map.Entry<String, Integer> e) -> e.getValue())
                        .reversed())
                .thenComparing(e -> e.getKey(), String.CASE_INSENSITIVE_ORDER))
        .map(
            e ->
                new DemographicCountItemResponse(
                    NOT_INFORMED_LABEL.equals(e.getKey()) ? NOT_INFORMED_KEY : e.getKey(),
                    e.getKey(),
                    e.getValue()))
        .toList();
  }

  private record LevelGroup(String key, String label, int order, Set<UUID> studentIds) {
    private LevelGroup(final String key, final String label, final int order) {
      this(key, label, order, new HashSet<>());
    }
  }
}
