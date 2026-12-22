package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassTeacher;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassDayRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassScheduleRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassTeacherRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.TeacherActivityReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivityDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivityScheduleResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherAssignedClassRow;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.PersonRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
public class GetTeacherActivityDetailUseCase {
  private static final Comparator<TeacherActivityScheduleResponse> SCHEDULE_ORDER =
      Comparator.comparingInt((TeacherActivityScheduleResponse item) -> item.dayOfWeek().ordinal())
          .thenComparing(TeacherActivityScheduleResponse::startTime)
          .thenComparing(TeacherActivityScheduleResponse::endTime);

  private final AcademicYearRepository academicYears;
  private final PersonRepository people;
  private final TeacherActivityReportRepository reportRepository;
  private final CourseClassDayRepository courseClassDays;
  private final CourseClassScheduleRepository courseClassSchedules;
  private final CourseClassTeacherRepository courseClassTeachers;
  private final ScopedAuthorizationService authorization;

  @Transactional(readOnly = true)
  public TeacherActivityDetailResponse execute(
      final UUID institutionId,
      final UUID teacherId,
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

    final var teacher =
        people
            .findByIdAndInstitution_Id(teacherId, institutionId)
            .filter(person -> !person.isDeleted())
            .orElseThrow(ScopedResourceNotFoundException::new);

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var assignedClasses =
        reportRepository.findAssignedClasses(
            institutionId, academicYearId, trainingPathId, teacherId, allPaths, paths);

    final String teacherName = teacher.getLastName() + ", " + teacher.getFirstName();
    if (assignedClasses.isEmpty()) {
      return new TeacherActivityDetailResponse(
          teacher.getId(), teacherName, teacher.getDocumentNumber(), year, 0, 0, 0, List.of());
    }

    final List<UUID> classIds =
        assignedClasses.stream().map(TeacherAssignedClassRow::courseClassId).distinct().toList();

    final var enrollments = reportRepository.findClassEnrollments(institutionId, classIds);
    final var schedulesByClass = loadSchedulesByClass(classIds);
    final var sharedTeachersByClass = loadSharedTeachersByClass(teacherId, classIds);

    final var detail =
        TeacherActivityReportAggregator.buildDetail(
            assignedClasses, enrollments, schedulesByClass, sharedTeachersByClass);

    return new TeacherActivityDetailResponse(
        teacher.getId(),
        teacherName,
        teacher.getDocumentNumber(),
        year,
        detail.classes().size(),
        detail.courseCount(),
        detail.uniqueStudentCount(),
        detail.classes());
  }

  private Map<UUID, List<TeacherActivityScheduleResponse>> loadSchedulesByClass(
      final List<UUID> classIds) {
    final List<CourseClassDay> days = courseClassDays.findByCourseClass_IdIn(classIds);
    if (days.isEmpty()) {
      return Map.of();
    }

    final List<UUID> dayIds = days.stream().map(CourseClassDay::getId).toList();
    final Map<UUID, List<CourseClassSchedule>> schedulesByDay =
        courseClassSchedules.findByDay_IdIn(dayIds).stream()
            .collect(Collectors.groupingBy(schedule -> schedule.getDay().getId()));

    final Map<UUID, List<TeacherActivityScheduleResponse>> byClass = new HashMap<>();
    for (final var day : days) {
      final UUID classId = day.getCourseClass().getId();
      final var daySchedules = schedulesByDay.getOrDefault(day.getId(), List.of());
      for (final var schedule : daySchedules) {
        byClass
            .computeIfAbsent(classId, ignored -> new ArrayList<>())
            .add(
                new TeacherActivityScheduleResponse(
                    day.getDayOfWeek(), schedule.getStartTime(), schedule.getEndTime()));
      }
    }

    byClass.values().forEach(list -> list.sort(SCHEDULE_ORDER));
    return byClass;
  }

  private Map<UUID, List<String>> loadSharedTeachersByClass(
      final UUID teacherId, final List<UUID> classIds) {
    final List<CourseClassTeacher> assignments =
        courseClassTeachers.findByCourseClass_IdIn(classIds);
    final Map<UUID, List<String>> byClass = new HashMap<>();

    for (final var assignment : assignments) {
      final var person = assignment.getPerson();
      if (person.getId().equals(teacherId)) {
        continue;
      }
      final String displayName = person.getLastName() + ", " + person.getFirstName();
      byClass
          .computeIfAbsent(assignment.getCourseClass().getId(), ignored -> new ArrayList<>())
          .add(displayName);
    }

    byClass.values().forEach(list -> list.sort(String.CASE_INSENSITIVE_ORDER));
    return byClass;
  }
}
