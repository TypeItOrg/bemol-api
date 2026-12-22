package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassTeacher;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassTeacherRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.InstrumentRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstrumentAvailabilityReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilityDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentCourseClassRow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetInstrumentAvailabilityDetailUseCase {
  private final AcademicYearRepository academicYears;
  private final InstrumentRepository instruments;
  private final InstrumentAvailabilityReportRepository reportRepository;
  private final InstrumentAvailabilityScheduleLoader scheduleLoader;
  private final CourseClassTeacherRepository courseClassTeachers;
  private final ScopedAuthorizationService authorization;

  @Transactional(readOnly = true)
  public InstrumentAvailabilityDetailResponse execute(
      final UUID institutionId,
      final UUID instrumentId,
      final UUID academicYearId,
      final @Nullable UUID trainingPathId) {
    final int year =
        academicYears
            .findByIdAndInstitution_Id(academicYearId, institutionId)
            .orElseThrow(AcademicYearNotFoundException::new)
            .getYear();

    final var access = authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ);
    final boolean allPaths = access.institutional();

    if (!allPaths && access.trainingPathIds().isEmpty()) {
      throw new ScopedResourceNotFoundException();
    }

    if (trainingPathId != null && !access.includes(trainingPathId)) {
      throw new ScopedResourceNotFoundException();
    }

    final var instrument =
        instruments
            .findByIdAndInstitution_Id(instrumentId, institutionId)
            .orElseThrow(ScopedResourceNotFoundException::new);

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var classes =
        reportRepository.findInstrumentClasses(
            institutionId, academicYearId, trainingPathId, instrumentId, allPaths, paths);

    if (classes.isEmpty()) {
      return new InstrumentAvailabilityDetailResponse(
          instrument.getId(), instrument.getName(), year, 0, 0, 0, null, 0, null, List.of());
    }

    final List<UUID> classIds =
        classes.stream().map(InstrumentCourseClassRow::courseClassId).distinct().toList();
    final var enrollments = reportRepository.findClassEnrollments(institutionId, classIds);
    final var availabilityByClass = scheduleLoader.loadByClassId(institutionId, classes);
    final var teachersByClass = loadTeachersByClass(classIds);

    final var detail =
        InstrumentAvailabilityAggregator.buildDetail(
            classes, enrollments, availabilityByClass, teachersByClass);

    return new InstrumentAvailabilityDetailResponse(
        instrument.getId(),
        instrument.getName(),
        year,
        detail.classes().size(),
        detail.courseCount(),
        detail.uniqueStudentCount(),
        detail.totalCapacity(),
        detail.occupiedCapacity(),
        detail.remainingCapacity(),
        detail.classes());
  }

  private Map<UUID, List<String>> loadTeachersByClass(final List<UUID> classIds) {
    final List<CourseClassTeacher> assignments =
        courseClassTeachers.findByCourseClass_IdIn(classIds);
    final Map<UUID, List<String>> byClass = new HashMap<>();

    for (final var assignment : assignments) {
      final var person = assignment.getPerson();
      final String displayName = person.getLastName() + ", " + person.getFirstName();
      byClass
          .computeIfAbsent(assignment.getCourseClass().getId(), ignored -> new ArrayList<>())
          .add(displayName);
    }

    byClass.values().forEach(list -> list.sort(String.CASE_INSENSITIVE_ORDER));
    return byClass;
  }
}
