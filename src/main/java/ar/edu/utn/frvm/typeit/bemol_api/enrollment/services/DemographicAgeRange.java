package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.DemographicReportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.DemographicReportMessages;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

record DemographicAgeRange(int from, int to) {
  private static final Pattern RANGE = Pattern.compile("([0-9]{1,9})-([0-9]{1,9})");

  static List<DemographicAgeRange> parse(final @Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return List.of();
    }

    final var ranges = new ArrayList<DemographicAgeRange>();
    for (final var token : raw.split(",", -1)) {
      final var matcher = RANGE.matcher(token.strip());
      if (!matcher.matches()) {
        throw new DemographicReportException(
            DemographicReportMessages.DEMOGRAPHIC_AGE_RANGE_INVALID);
      }
      final int from = Integer.parseInt(matcher.group(1));
      final int to = Integer.parseInt(matcher.group(2));
      if (from > to) {
        throw new DemographicReportException(
            DemographicReportMessages.DEMOGRAPHIC_AGE_RANGE_INVALID);
      }
      ranges.add(new DemographicAgeRange(from, to));
    }

    ranges.sort(Comparator.comparingInt(DemographicAgeRange::from));
    for (int index = 1; index < ranges.size(); index++) {
      if (ranges.get(index).from() <= ranges.get(index - 1).to()) {
        throw new DemographicReportException(
            DemographicReportMessages.DEMOGRAPHIC_AGE_RANGE_OVERLAP);
      }
    }
    return List.copyOf(ranges);
  }

  boolean includes(final int age) {
    return from <= age && age <= to;
  }

  String label() {
    return from == to ? from + " años" : from + "–" + to + " años";
  }

  String parameter() {
    return from + "-" + to;
  }
}
