package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.DemographicReportRepository.PopulationRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportResponse.Count;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportResponse.Group;
import java.time.LocalDate;
import java.time.Period;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

final class DemographicReportCounts {
  private static final String UNKNOWN = "No informado";
  private static final String OUTSIDE = "Fuera de los rangos";
  private static final String UNCONFIGURED = "Sin rangos configurados";

  private final Set<UUID> people = new HashSet<>();
  private final Map<String, Set<UUID>> levels = new HashMap<>();
  private final Map<String, Set<UUID>> sexes = new HashMap<>();
  private final Map<String, Set<UUID>> countries = new HashMap<>();
  private final Map<String, Set<UUID>> schooling = new HashMap<>();
  private final Map<String, Set<UUID>> ages = new HashMap<>();

  DemographicReportCounts(
      final List<PopulationRow> population,
      final List<DemographicAgeRange> ranges,
      final LocalDate at) {
    ranges.forEach(range -> ages.put(range.label(), new HashSet<>()));
    for (final var row : population) {
      final var person = row.getPersonId();
      add(levels, row.getLevelName(), person);
      if (people.add(person)) {
        add(sexes, sex(row.getRecordedSex()), person);
        add(countries, row.getCountryName(), person);
        add(schooling, secondaryLabel(row.getSecondaryCompleted()), person);
        add(ages, ageGroup(row.getBirthDate(), at, ranges), person);
      }
    }
  }

  long total() {
    return people.size();
  }

  List<Group> groups(final List<DemographicAgeRange> ranges) {
    final var ageOrder =
        new java.util.ArrayList<>(ranges.stream().map(range -> range.label()).toList());
    ageOrder.addAll(List.of(OUTSIDE, UNCONFIGURED, UNKNOWN));

    return List.of(
        alphabetical("Nivel", levels),
        ordered("Sexo registrado", sexes, List.of("Hombre", "Mujer", UNKNOWN)),
        alphabetical("Nacionalidad", countries),
        ordered("Secundario completo", schooling, List.of("Sí", "No", UNKNOWN)),
        ordered("Edad", ages, ageOrder));
  }

  private static Group alphabetical(final String title, final Map<String, Set<UUID>> counts) {
    final var order =
        counts.keySet().stream()
            .sorted(
                Comparator.comparing((String label) -> label.equals(UNKNOWN))
                    .thenComparing(String.CASE_INSENSITIVE_ORDER))
            .toList();
    return ordered(title, counts, order);
  }

  private static Group ordered(
      final String title, final Map<String, Set<UUID>> counts, final List<String> order) {
    return new Group(
        title,
        order.stream()
            .filter(counts::containsKey)
            .map(label -> new Count(label, counts.getOrDefault(label, Set.of()).size()))
            .toList());
  }

  private static void add(
      final Map<String, Set<UUID>> target, final @Nullable String label, final UUID person) {
    target.computeIfAbsent(label == null ? UNKNOWN : label, key -> new HashSet<>()).add(person);
  }

  private static String secondaryLabel(final @Nullable Boolean completed) {
    if (completed == null) {
      return UNKNOWN;
    }
    return completed ? "Sí" : "No";
  }

  private static String sex(final @Nullable String recorded) {
    return switch (recorded) {
      case "MALE" -> "Hombre";
      case "FEMALE" -> "Mujer";
      case null, default -> UNKNOWN;
    };
  }

  private static String ageGroup(
      final @Nullable LocalDate birthDate,
      final LocalDate at,
      final List<DemographicAgeRange> ranges) {
    if (birthDate == null || birthDate.isAfter(at)) {
      return UNKNOWN;
    }
    if (ranges.isEmpty()) {
      return UNCONFIGURED;
    }
    final int age = Period.between(birthDate, at).getYears();
    return ranges.stream()
        .filter(range -> range.includes(age))
        .findFirst()
        .map(range -> range.label())
        .orElse(OUTSIDE);
  }
}
