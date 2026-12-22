package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstitutionalAcademicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstitutionalAcademicReportResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetInstitutionalAcademicReportUseCase {
  private final AcademicYearRepository academicYears;
  private final InstitutionalAcademicReportRepository reports;
  private final ScopedAuthorizationService authorization;

  @Transactional(readOnly = true)
  public InstitutionalAcademicReportResponse execute(
      final UUID institutionId, final UUID academicYearId) {
    final int year =
        academicYears
            .findByIdAndInstitution_Id(academicYearId, institutionId)
            .orElseThrow(AcademicYearNotFoundException::new)
            .getYear();
    final var access = authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ);
    final boolean allPaths = access.institutional();

    if (!allPaths && access.trainingPathIds().isEmpty()) {
      return new InstitutionalAcademicReportResponse(
          AcademicCycleActivityResponse.empty(year), List.of(), List.of(), List.of());
    }

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var history = reports.summarizeCycles(institutionId, year - 5, year, allPaths, paths);
    final var cycle =
        history.stream()
            .filter(activity -> activity.year() == year)
            .findFirst()
            .orElseGet(() -> AcademicCycleActivityResponse.empty(year));

    return new InstitutionalAcademicReportResponse(
        cycle,
        history,
        reports.countStudentsByTeacher(institutionId, academicYearId, allPaths, paths),
        reports.countApprovalsBySpace(institutionId, academicYearId, allPaths, paths));
  }
}
