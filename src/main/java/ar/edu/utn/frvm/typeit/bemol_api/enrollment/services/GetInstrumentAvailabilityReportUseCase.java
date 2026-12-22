package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstrumentAvailabilityReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilityReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentCourseClassRow;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetInstrumentAvailabilityReportUseCase {
  private final AcademicYearRepository academicYears;
  private final InstrumentAvailabilityReportRepository reportRepository;
  private final InstrumentAvailabilityScheduleLoader scheduleLoader;
  private final ScopedAuthorizationService authorization;

  @Transactional(readOnly = true)
  public InstrumentAvailabilityReportResponse execute(
      final UUID institutionId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final @Nullable UUID instrumentId) {
    final int year =
        academicYears
            .findByIdAndInstitution_Id(academicYearId, institutionId)
            .orElseThrow(AcademicYearNotFoundException::new)
            .getYear();

    final var access = authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ);
    final boolean allPaths = access.institutional();

    if (!allPaths && access.trainingPathIds().isEmpty()) {
      return new InstrumentAvailabilityReportResponse(year, 0, 0, List.of());
    }

    if (trainingPathId != null && !access.includes(trainingPathId)) {
      return new InstrumentAvailabilityReportResponse(year, 0, 0, List.of());
    }

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var instruments = reportRepository.findInstruments(institutionId, instrumentId);
    final var classes =
        reportRepository.findInstrumentClasses(
            institutionId, academicYearId, trainingPathId, instrumentId, allPaths, paths);

    final Set<UUID> classIds =
        classes.stream().map(InstrumentCourseClassRow::courseClassId).collect(Collectors.toSet());
    final var enrollments =
        classIds.isEmpty()
            ? List
                .<ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentClassEnrollmentRow>
                    of()
            : reportRepository.findClassEnrollments(institutionId, classIds);
    final var availabilityByClass =
        classes.isEmpty()
            ? Map.<UUID, InstrumentAvailabilityScheduleLoader.ClassAvailability>of()
            : scheduleLoader.loadByClassId(institutionId, classes);

    final var summary =
        InstrumentAvailabilityAggregator.summarizeInstruments(
            instruments, classes, enrollments, availabilityByClass);

    return new InstrumentAvailabilityReportResponse(
        year, summary.instruments().size(), summary.totalUniqueStudents(), summary.instruments());
  }
}
