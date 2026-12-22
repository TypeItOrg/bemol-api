package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.TeacherActivityReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivityReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherAssignedClassRow;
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
public class GetTeacherActivityReportUseCase {
  private final AcademicYearRepository academicYears;
  private final TeacherActivityReportRepository reportRepository;
  private final ScopedAuthorizationService authorization;

  @Transactional(readOnly = true)
  public TeacherActivityReportResponse execute(
      final UUID institutionId, final UUID academicYearId, final @Nullable UUID trainingPathId) {
    final int year =
        academicYears
            .findByIdAndInstitution_Id(academicYearId, institutionId)
            .orElseThrow(AcademicYearNotFoundException::new)
            .getYear();

    final var access = authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ);
    final boolean allPaths = access.institutional();

    if (!allPaths && access.trainingPathIds().isEmpty()) {
      return new TeacherActivityReportResponse(year, 0, 0, List.of());
    }

    if (trainingPathId != null && !access.includes(trainingPathId)) {
      return new TeacherActivityReportResponse(year, 0, 0, List.of());
    }

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var assignedClasses =
        reportRepository.findAssignedClasses(
            institutionId, academicYearId, trainingPathId, null, allPaths, paths);

    if (assignedClasses.isEmpty()) {
      return new TeacherActivityReportResponse(year, 0, 0, List.of());
    }

    final Set<UUID> classIds =
        assignedClasses.stream()
            .map(TeacherAssignedClassRow::courseClassId)
            .collect(Collectors.toSet());
    final var enrollments = reportRepository.findClassEnrollments(institutionId, classIds);
    final var teachers =
        TeacherActivityReportAggregator.summarizeTeachers(assignedClasses, enrollments);

    return new TeacherActivityReportResponse(year, teachers.size(), classIds.size(), teachers);
  }
}
