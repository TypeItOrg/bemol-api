package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassDayRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassScheduleRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseIndividualSlot;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentScheduleRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseIndividualSlotRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseCapacityService {
  private final CourseClassRepository courseClassRepository;
  private final CourseClassDayRepository courseClassDayRepository;
  private final CourseClassScheduleRepository courseClassScheduleRepository;
  private final CourseEnrollmentScheduleRepository enrollmentScheduleRepository;
  private final CourseIndividualSlotRepository slotRepository;

  public boolean hasCapacity(final Course course) {
    return findCoursesWithCapacity(course.getInstitution().getId(), List.of(course))
        .contains(course.getId());
  }

  public Set<UUID> findCoursesWithCapacity(final UUID institutionId, final List<Course> courses) {
    final var activeCourseIds =
        courses.stream().filter(Course::isActive).map(Course::getId).toList();
    if (activeCourseIds.isEmpty()) {
      return Set.of();
    }

    final var classes =
        courseClassRepository.findByInstitution_IdAndCourse_IdIn(institutionId, activeCourseIds);
    final var capacity = readClassCapacity(institutionId, classes);

    return classes.stream()
        .filter(
            courseClass ->
                capacity.getOrDefault(courseClass.getId(), List.of()).stream()
                    .anyMatch(CourseClassDayCapacity::hasCapacity))
        .map(courseClass -> courseClass.getCourse().getId())
        .collect(Collectors.toSet());
  }

  Map<UUID, List<CourseClassDayCapacity>> readClassCapacity(
      final UUID institutionId, final List<CourseClass> classes) {
    if (classes.isEmpty()) {
      return Map.of();
    }

    final var classIds = classes.stream().map(CourseClass::getId).toList();
    final var days = courseClassDayRepository.findByCourseClass_IdIn(classIds);
    if (days.isEmpty()) {
      return Map.of();
    }

    final var dayIds = days.stream().map(day -> day.getId()).toList();
    final var schedules = courseClassScheduleRepository.findByDay_IdIn(dayIds);
    final var schedulesByDay =
        schedules.stream().collect(Collectors.groupingBy(schedule -> schedule.getDay().getId()));
    final var activeAssignments =
        enrollmentScheduleRepository.findActiveByDays(institutionId, dayIds);
    final var occupiedByDay =
        activeAssignments.stream()
            .collect(
                Collectors.groupingBy(
                    assignment -> assignment.getSchedule().getDay().getId(),
                    Collectors.summingInt(assignment -> 1)));
    final var occupiedSlotIds =
        activeAssignments.stream()
            .filter(assignment -> assignment.getIndividualSlot() != null)
            .map(assignment -> assignment.getIndividualSlot().getId())
            .collect(Collectors.toSet());
    final var individualClasses =
        classes.stream()
            .filter(
                courseClass ->
                    courseClass.getCourse().getAcademicSpace().getFormat()
                        == AcademicSpaceFormat.INDIVIDUAL)
            .map(CourseClass::getId)
            .collect(Collectors.toSet());
    final var individualScheduleIds =
        schedules.stream()
            .filter(
                schedule -> individualClasses.contains(schedule.getDay().getCourseClass().getId()))
            .map(schedule -> schedule.getId())
            .toList();
    final var slotsBySchedule =
        individualScheduleIds.isEmpty()
            ? Map.<UUID, List<CourseIndividualSlot>>of()
            : slotRepository.findBySchedule_IdIn(individualScheduleIds).stream()
                .collect(Collectors.groupingBy(slot -> slot.getSchedule().getId()));

    return days.stream()
        .sorted(Comparator.comparing(day -> day.getDayOfWeek()))
        .map(
            day -> {
              final var ranges =
                  schedulesByDay.getOrDefault(day.getId(), List.of()).stream()
                      .sorted(Comparator.comparing(range -> range.getStartTime()))
                      .map(
                          range -> {
                            final var slots =
                                slotsBySchedule.getOrDefault(range.getId(), List.of()).stream()
                                    .sorted(
                                        Comparator.comparing(CourseIndividualSlot::getStartTime))
                                    .map(
                                        slot ->
                                            new CourseClassDayCapacity.Slot(
                                                slot, occupiedSlotIds.contains(slot.getId())))
                                    .toList();
                            return new CourseClassDayCapacity.Schedule(range, slots);
                          })
                      .toList();
              return new CourseClassDayCapacity(
                  day,
                  individualClasses.contains(day.getCourseClass().getId()),
                  occupiedByDay.getOrDefault(day.getId(), 0),
                  ranges);
            })
        .collect(Collectors.groupingBy(capacity -> capacity.day().getCourseClass().getId()));
  }
}
