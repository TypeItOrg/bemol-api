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

record DemographicReportPeriod(LocalDate endDate, Instant asOf) {
  static DemographicReportPeriod resolve(
      final AcademicYear year, final DemographicReportQuery query, final Instant now) {
    if (year.getStatus() == AcademicYearStatus.PLANNED) {
      throw new DemographicReportException(DemographicReportMessages.DEMOGRAPHIC_YEAR_PLANNED);
    }
    if (year.getStatus() == AcademicYearStatus.CLOSED) {
      final var end = closingDate(year, query.endDate());
      final var cutoff = end.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant();
      if (query.asOf() != null && !query.asOf().equals(cutoff)) {
        throw invalid();
      }
      return new DemographicReportPeriod(end, cutoff);
    }

    final var cutoff = query.asOf() == null ? now : query.asOf();
    if (cutoff.isAfter(now)) {
      throw invalid();
    }
    final var end = cutoff.atZone(BUSINESS_ZONE).toLocalDate();
    if (query.endDate() != null && !query.endDate().equals(end)) {
      throw invalid();
    }
    return new DemographicReportPeriod(end, cutoff);
  }

  private static LocalDate closingDate(
      final AcademicYear year, final @Nullable LocalDate requested) {
    final var configured = year.getEndDate();
    if (configured != null && requested != null && !requested.equals(configured)) {
      throw invalid();
    }
    final var end = configured == null ? requested : configured;
    if (end == null) {
      throw new DemographicReportException(DemographicReportMessages.DEMOGRAPHIC_END_DATE_REQUIRED);
    }

    final var start = year.getStartDate();
    final var endsBeforeStart = start != null && end.isBefore(start);
    if (endsBeforeStart || end.getYear() < year.getYear() || end.getYear() > year.getYear() + 1) {
      throw invalid();
    }
    return end;
  }

  private static DemographicReportException invalid() {
    return new DemographicReportException(DemographicReportMessages.DEMOGRAPHIC_PERIOD_INVALID);
  }
}
