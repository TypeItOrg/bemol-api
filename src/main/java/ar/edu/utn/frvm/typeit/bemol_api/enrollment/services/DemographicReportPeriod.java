package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.common.time.BusinessDateProvider.BUSINESS_ZONE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicYearStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.DemographicReportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.DemographicReportMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportQuery;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

record DemographicReportPeriod(LocalDate startDate, LocalDate endDate, Instant asOf) {
  static DemographicReportPeriod resolve(
      final AcademicYear year, final DemographicReportQuery query, final Instant now) {
    if (year.getStatus() == AcademicYearStatus.PLANNED) {
      throw new DemographicReportException(DemographicReportMessages.DEMOGRAPHIC_YEAR_PLANNED);
    }
    final var start = configuredDate(year.getStartDate(), query.startDate());
    if (start.getYear() != year.getYear()) {
      throw invalid();
    }
    if (year.getStatus() == AcademicYearStatus.CLOSED) {
      final var end = configuredDate(year.getEndDate(), query.endDate());
      if (start.isAfter(end) || end.getYear() > year.getYear() + 1) {
        throw invalid();
      }
      final var cutoff = startOf(end.plusDays(1));
      if (query.asOf() != null && !query.asOf().equals(cutoff)) {
        throw invalid();
      }
      return new DemographicReportPeriod(start, end, cutoff);
    }

    final var cutoff = query.asOf() == null ? now : query.asOf();
    if (cutoff.isAfter(now) || cutoff.isBefore(startOf(start))) {
      throw invalid();
    }
    final var end = cutoff.atZone(BUSINESS_ZONE).toLocalDate();
    if (query.endDate() != null && !query.endDate().equals(end)) {
      throw invalid();
    }
    return new DemographicReportPeriod(start, end, cutoff);
  }

  Instant startsAt() {
    return startOf(startDate);
  }

  private static Instant startOf(final LocalDate date) {
    return date.atStartOfDay(BUSINESS_ZONE).toInstant();
  }

  private static LocalDate configuredDate(
      final @Nullable LocalDate configured, final @Nullable LocalDate requested) {
    if (configured != null) {
      if (requested != null && !requested.equals(configured)) {
        throw invalid();
      }
      return configured;
    }
    if (requested == null) {
      throw new DemographicReportException(DemographicReportMessages.DEMOGRAPHIC_DATES_REQUIRED);
    }
    return requested;
  }

  private static DemographicReportException invalid() {
    return new DemographicReportException(DemographicReportMessages.DEMOGRAPHIC_PERIOD_INVALID);
  }
}
