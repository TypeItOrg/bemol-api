package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_APPLICATIONS_READ;
import static ar.edu.utn.frvm.typeit.bemol_api.common.time.BusinessDateProvider.BUSINESS_ZONE;
import static ar.edu.utn.frvm.typeit.bemol_api.security.handlers.SecurityErrorMessages.DEFAULT_FORBIDDEN_MESSAGE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicLevelNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.TrainingPathNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicLevelRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.TrainingPathRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.DemographicReportMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.ApplicationReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportResponse.Association;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportResponse.Level;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportResponse.Row;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.RecordedSex;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ApplicationReportUseCase {
  private static final Set<UUID> UNRESTRICTED = Set.of(new UUID(0, 0));

  private final ScopedAuthorizationService authorization;
  private final AcademicYearRepository years;
  private final TrainingPathRepository paths;
  private final AcademicLevelRepository levels;
  private final ApplicationReportRepository applications;
  private final Clock clock;

  public ApplicationReportResponse report(
      final UUID institutionId, final ApplicationReportQuery query, final Pageable page) {
    final var scope = scope(institutionId, query);
    final var levelName = levelName(institutionId, query.levelId(), scope);
    final var result =
        applications.applications(
            institutionId,
            query.academicYearId(),
            scope.allPaths(),
            scope.paths(),
            status(query),
            query.levelId(),
            scope.startsAt(),
            scope.endsBefore(),
            unsorted(page));
    final var ids =
        result.getContent().stream().map(ApplicationReportRepository.Row::getId).toList();
    final var associations =
        ids.isEmpty()
            ? Map.<UUID, List<ApplicationReportRepository.Association>>of()
            : applications.associations(institutionId, ids).stream()
                .collect(
                    Collectors.groupingBy(
                        ApplicationReportRepository.Association::getApplicationId));
    final var ageDate = scope.asOf().atZone(BUSINESS_ZONE).toLocalDate();
    return new ApplicationReportResponse(
        scope.year(),
        scope.asOf(),
        ageDate,
        scope.startDate(),
        scope.endsBefore().minusNanos(1).atZone(BUSINESS_ZONE).toLocalDate(),
        scope.pathName(),
        levelName,
        PaginatedResponse.from(
            result.map(
                row -> toRow(row, ageDate, associations.getOrDefault(row.getId(), List.of())))));
  }

  public PaginatedResponse<Level> levels(
      final UUID institutionId,
      final ApplicationReportQuery query,
      final @Nullable UUID id,
      final @Nullable String search,
      final Pageable page) {
    final var scope = scope(institutionId, query);
    if (id != null) {
      levelName(institutionId, id, scope);
    }
    final var options =
        applications.levels(
            institutionId,
            query.academicYearId(),
            scope.allPaths(),
            scope.paths(),
            status(query),
            scope.startsAt(),
            scope.endsBefore(),
            id,
            search,
            unsorted(page));
    return PaginatedResponse.from(options.map(level -> new Level(level.getId(), level.getName())));
  }

  private Scope scope(final UUID institutionId, final ApplicationReportQuery query) {
    final var access = authorization.managementAccess(REPORT_APPLICATIONS_READ);
    if (!access.institutional() && access.trainingPathIds().isEmpty()) {
      throw new AccessDeniedException(DEFAULT_FORBIDDEN_MESSAGE);
    }
    final var year =
        years
            .findByIdAndInstitution_Id(query.academicYearId(), institutionId)
            .orElseThrow(AcademicYearNotFoundException::new);
    final var pathId = query.trainingPathId();
    if (pathId != null && !access.includes(pathId)) {
      throw new TrainingPathNotFoundException();
    }
    final var pathName =
        pathId == null
            ? "Todos los autorizados"
            : paths
                .findByIdAndInstitution_Id(pathId, institutionId)
                .orElseThrow(TrainingPathNotFoundException::new)
                .getName();
    final var scopePaths = pathId == null ? access.trainingPathIds() : Set.of(pathId);
    final boolean allPaths = pathId == null && access.institutional();
    final var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
    final var asOf = query.asOf() == null ? now : query.asOf();
    if (asOf.isAfter(now)) {
      throw new EnrollmentValidationException(
          DemographicReportMessages.APPLICATION_REPORT_CUTOFF_INVALID);
    }
    final var limit = asOf.plus(1, ChronoUnit.MICROS);
    final var startDate = year.getStartDate();
    final var startsAt = startDate == null ? Instant.EPOCH : startOf(startDate);
    final var endsAt = year.getEndDate() == null ? limit : startOf(year.getEndDate().plusDays(1));
    final var endsBefore = endsAt.isBefore(limit) ? endsAt : limit;
    return new Scope(
        year.getYear(),
        asOf,
        startDate,
        startsAt,
        endsBefore,
        pathName,
        allPaths,
        allPaths ? UNRESTRICTED : scopePaths);
  }

  private String levelName(final UUID institutionId, final @Nullable UUID id, final Scope scope) {
    if (id == null) {
      return "Todos";
    }
    final var level =
        levels
            .findByIdAndStudyPlan_Institution_Id(id, institutionId)
            .orElseThrow(AcademicLevelNotFoundException::new);
    final var path = level.getStudyPlan().getTrainingPath();
    if (!scope.allPaths() && !scope.paths().contains(path.getId())) {
      throw new AcademicLevelNotFoundException();
    }
    return level.getName() + " · " + path.getName();
  }

  private static Row toRow(
      final ApplicationReportRepository.Row row,
      final LocalDate ageDate,
      final List<ApplicationReportRepository.Association> entries) {
    final var birthDate = row.getBirthDate();
    final Integer age =
        birthDate == null || birthDate.isAfter(ageDate)
            ? null
            : Period.between(birthDate, ageDate).getYears();
    final var sex = row.getRecordedSex() == null ? null : RecordedSex.valueOf(row.getRecordedSex());
    final var associations =
        entries.stream()
            .map(
                entry ->
                    new Association(
                        entry.getId(),
                        entry.getSpaceName(),
                        entry.getLevelName(),
                        entry.getPlanName(),
                        entry.getPlanVersion(),
                        entry.getInstrumentName()))
            .toList();
    return new Row(
        row.getId(),
        row.getFirstName(),
        row.getLastName(),
        row.getDocumentNumber(),
        age,
        sex,
        row.getNationality(),
        row.getSecondaryCompleted(),
        row.getTrainingPath(),
        row.getPreferredShift(),
        row.getMediaConsent(),
        EnrollmentApplicationStatus.valueOf(row.getStatus()),
        associations);
  }

  private static @Nullable String status(final ApplicationReportQuery query) {
    return query.applicationStatus() == null ? null : query.applicationStatus().name();
  }

  private static Instant startOf(final LocalDate date) {
    return date.atStartOfDay(BUSINESS_ZONE).toInstant();
  }

  private static PageRequest unsorted(final Pageable page) {
    return PageRequest.of(page.getPageNumber(), page.getPageSize());
  }

  private record Scope(
      int year,
      Instant asOf,
      @Nullable LocalDate startDate,
      Instant startsAt,
      Instant endsBefore,
      String pathName,
      boolean allPaths,
      Set<UUID> paths) {}
}
