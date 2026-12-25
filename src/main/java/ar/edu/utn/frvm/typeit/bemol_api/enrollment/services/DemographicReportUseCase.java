package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.REPORT_DEMOGRAPHICS_READ;
import static ar.edu.utn.frvm.typeit.bemol_api.security.handlers.SecurityErrorMessages.DEFAULT_FORBIDDEN_MESSAGE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicLevel;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicLevelNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.TrainingPathNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.TrainingPathRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.AcademicSelectionOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.DemographicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstitutionalAcademicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportResponse;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DemographicReportUseCase {
  private static final Set<UUID> UNRESTRICTED = Set.of(new UUID(0, 0));

  private final ScopedAuthorizationService authorization;
  private final AcademicYearRepository years;
  private final TrainingPathRepository paths;
  private final InstitutionalAcademicReportRepository academicReports;
  private final DemographicReportRepository demographics;
  private final Clock clock;

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public DemographicReportResponse report(
      final UUID institutionId, final DemographicReportQuery query) {
    final var scope = scope(institutionId, query.academicYearId(), query.trainingPathId());
    final var period =
        DemographicReportPeriod.resolve(
            scope.year(), query, clock.instant().truncatedTo(ChronoUnit.MICROS));
    final var ranges = DemographicAgeRange.parse(query.ageRanges());
    final var level =
        query.levelId() == null
            ? "Todos"
            : levelPage(institutionId, scope, query.levelId(), null, PageRequest.of(0, 1)).stream()
                .findFirst()
                .map(this::levelName)
                .orElseThrow(AcademicLevelNotFoundException::new);

    final var population =
        demographics.population(
            institutionId,
            scope.year().getId(),
            scope.allPaths(),
            scope.paths(),
            query.levelId(),
            period.startsAt(),
            period.asOf());
    final var counts = new DemographicReportCounts(population, ranges, period.endDate());
    return new DemographicReportResponse(
        scope.year().getYear(),
        scope.pathName(),
        level,
        period.startDate(),
        period.endDate(),
        period.asOf(),
        ranges.stream().map(DemographicAgeRange::parameter).collect(Collectors.joining(",")),
        counts.total(),
        counts.groups(ranges));
  }

  @Transactional(readOnly = true)
  public PaginatedResponse<AcademicSelectionOptionResponse> levels(
      final UUID institutionId,
      final UUID yearId,
      final @Nullable UUID pathId,
      final @Nullable UUID levelId,
      final @Nullable String search,
      final Pageable page) {
    final var scope = scope(institutionId, yearId, pathId);
    return PaginatedResponse.from(
        levelPage(institutionId, scope, levelId, search, page)
            .map(
                level ->
                    new AcademicSelectionOptionResponse(
                        level.getId(),
                        levelName(level),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null)));
  }

  private Page<AcademicLevel> levelPage(
      final UUID institutionId,
      final Scope scope,
      final @Nullable UUID levelId,
      final @Nullable String search,
      final Pageable page) {
    return demographics.levels(
        institutionId,
        scope.year().getId(),
        scope.allPaths(),
        scope.paths(),
        levelId,
        search,
        PageRequest.of(page.getPageNumber(), page.getPageSize()));
  }

  private String levelName(final AcademicLevel level) {
    return level.getName() + " · " + level.getStudyPlan().getTrainingPath().getName();
  }

  private Scope scope(final UUID institutionId, final UUID yearId, final @Nullable UUID pathId) {
    final var access = authorization.managementAccess(REPORT_DEMOGRAPHICS_READ);
    if (!access.institutional() && access.trainingPathIds().isEmpty()) {
      throw new AccessDeniedException(DEFAULT_FORBIDDEN_MESSAGE);
    }
    final var year =
        years
            .findByIdAndInstitution_Id(yearId, institutionId)
            .orElseThrow(AcademicYearNotFoundException::new);
    if (!access.institutional()
        && !academicReports.hasCoursesInPaths(institutionId, yearId, access.trainingPathIds())) {
      throw new AcademicYearNotFoundException();
    }
    if (pathId == null) {
      return new Scope(
          year,
          "Todos los autorizados",
          access.institutional(),
          access.institutional() ? UNRESTRICTED : access.trainingPathIds());
    }
    if (!access.includes(pathId)) {
      throw new TrainingPathNotFoundException();
    }
    final var path =
        paths
            .findByIdAndInstitution_Id(pathId, institutionId)
            .orElseThrow(TrainingPathNotFoundException::new);
    return new Scope(year, path.getName(), false, Set.of(pathId));
  }

  private record Scope(AcademicYear year, String pathName, boolean allPaths, Set<UUID> paths) {}
}
