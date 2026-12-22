package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.time.BusinessDateProvider;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.DetailedEnrollmentReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentApplicationRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentCourseRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentReportResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetDetailedEnrollmentReportUseCase {
  private final AcademicYearRepository academicYears;
  private final DetailedEnrollmentReportRepository reportRepository;
  private final ScopedAuthorizationService authorization;
  private final BusinessDateProvider businessDateProvider;

  @Transactional(readOnly = true)
  public DetailedEnrollmentReportResponse execute(
      final UUID institutionId,
      final @Nullable UUID academicYearId,
      final @Nullable UUID trainingPathId,
      final @Nullable UUID academicLevelId,
      final @Nullable EnrollmentApplicationStatus status) {
    final Integer year =
        academicYearId == null
            ? null
            : academicYears
                .findByIdAndInstitution_Id(academicYearId, institutionId)
                .orElseThrow(AcademicYearNotFoundException::new)
                .getYear();

    final LocalDate reportDate = businessDateProvider.today();
    final var access = authorization.managementAccess(PermissionCode.ENROLLMENT_APPLICATION_READ);
    final boolean allPaths = access.institutional();

    if (!allPaths && access.trainingPathIds().isEmpty()) {
      return new DetailedEnrollmentReportResponse(reportDate, year, 0, List.of(), List.of());
    }

    if (trainingPathId != null && !access.includes(trainingPathId)) {
      return new DetailedEnrollmentReportResponse(reportDate, year, 0, List.of(), List.of());
    }

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var availableLevels =
        reportRepository.findAvailableLevels(institutionId, trainingPathId, allPaths, paths);
    final var applications =
        reportRepository.findApplications(
            institutionId,
            academicYearId,
            trainingPathId,
            academicLevelId,
            status,
            allPaths,
            paths);

    if (applications.isEmpty()) {
      return new DetailedEnrollmentReportResponse(reportDate, year, 0, availableLevels, List.of());
    }

    final List<UUID> applicationIds =
        applications.stream().map(DetailedEnrollmentApplicationRow::applicationId).toList();
    final List<DetailedEnrollmentCourseRow> courses =
        reportRepository.findApplicationCourses(institutionId, applicationIds);
    final var rows = DetailedEnrollmentReportAssembler.assemble(applications, courses, reportDate);

    return new DetailedEnrollmentReportResponse(
        reportDate, year, rows.size(), availableLevels, rows);
  }
}
