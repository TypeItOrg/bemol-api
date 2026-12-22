package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.time.BusinessDateProvider;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.StudentDemographicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicHighlightsResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PersonEducationFallbackRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicEnrollmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicReportResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetStudentDemographicReportUseCase {
  private final AcademicYearRepository academicYears;
  private final StudentDemographicReportRepository reportRepository;
  private final ScopedAuthorizationService authorization;
  private final BusinessDateProvider businessDateProvider;

  @Transactional(readOnly = true)
  public StudentDemographicReportResponse execute(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final @Nullable UUID academicLevelId,
      final @Nullable LocalDate referenceDate) {
    final int year =
        academicYears
            .findByIdAndInstitution_Id(academicYearId, institutionId)
            .orElseThrow(AcademicYearNotFoundException::new)
            .getYear();

    final LocalDate effectiveReferenceDate =
        referenceDate == null ? businessDateProvider.today() : referenceDate;

    final var access = authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ);
    final boolean allPaths = access.institutional();

    if (!allPaths && access.trainingPathIds().isEmpty()) {
      return empty(year, effectiveReferenceDate, List.of());
    }

    if (trainingPathId != null && !access.includes(trainingPathId)) {
      return empty(year, effectiveReferenceDate, List.of());
    }

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var availableLevels =
        reportRepository.findAvailableLevels(institutionId, trainingPathId, allPaths, paths);
    final var rows =
        reportRepository.findEffectiveEnrollments(
            institutionId, academicYearId, trainingPathId, academicLevelId, allPaths, paths);

    if (rows.isEmpty()) {
      return empty(year, effectiveReferenceDate, availableLevels);
    }

    final Set<UUID> personIdsNeedingFallback =
        rows.stream()
            .filter(r -> r.appEducationLevel() == null && r.appSecondaryCompleted() == null)
            .map(StudentDemographicEnrollmentRow::personId)
            .collect(Collectors.toSet());
    final List<PersonEducationFallbackRow> fallbackEducation =
        personIdsNeedingFallback.isEmpty()
            ? List.of()
            : reportRepository.findFallbackEducationByPeople(
                institutionId, personIdsNeedingFallback);

    return StudentDemographicReportAggregator.aggregate(
        year, effectiveReferenceDate, rows, fallbackEducation, availableLevels);
  }

  private static StudentDemographicReportResponse empty(
      final int year,
      final LocalDate referenceDate,
      final List<
              ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicLevelOptionResponse>
          availableLevels) {
    return new StudentDemographicReportResponse(
        year,
        referenceDate,
        0,
        new DemographicHighlightsResponse(0, 0, 0),
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        availableLevels);
  }
}
