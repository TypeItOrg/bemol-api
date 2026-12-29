package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollmentSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentScheduleRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentSchedules.Assignment;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseEnrollmentAvailability {
  private final CourseEnrollmentRepository enrollments;
  private final CourseEnrollmentScheduleRepository schedules;

  @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
  public void requireAvailable(
      final UUID institutionId,
      final Student student,
      final Course course,
      final List<Assignment> assignments) {
    if (enrollments
        .findByStudentAndCourseAndStatus(
            institutionId, student.getId(), course.getId(), CourseEnrollmentStatus.ENROLLED)
        .isPresent()) {
      throw new EnrollmentValidationException(EnrollmentMessages.COURSE_ALREADY_ENROLLED);
    }

    requireCapacity(institutionId, assignments);
    requireCompatibleSchedules(institutionId, student, course, assignments);
  }

  private void requireCapacity(final UUID institutionId, final List<Assignment> assignments) {
    for (final var assignment : assignments) {
      int dayCount = schedules.findActiveByDay(institutionId, assignment.day().getId()).size();
      boolean slotOccupied =
          assignment.slot() != null
              && !schedules
                  .findActiveByIndividualSlot(institutionId, assignment.slot().getId())
                  .isEmpty();
      if (dayFull(assignment.day().getCapacity(), dayCount) || slotOccupied) {
        throw new EnrollmentValidationException(EnrollmentMessages.COURSE_CAPACITY_EXCEEDED);
      }
    }
  }

  private void requireCompatibleSchedules(
      final UUID institutionId,
      final Student student,
      final Course course,
      final List<Assignment> assignments) {
    final var existing = schedules.findActiveByStudent(institutionId, student.getId());
    for (final var requested : assignments) {
      for (final var current : existing) {
        final boolean conflict =
            overlaps(
                course,
                requested,
                current.getCourseEnrollment().getCourse(),
                current.getDayOfWeek(),
                current.getStartTime(),
                current.getEndTime());
        if (conflict) {
          throw new EnrollmentValidationException(EnrollmentMessages.COURSE_ASSIGNMENT_CONFLICT);
        }
      }
    }
  }

  public BatchProjection project(final UUID institutionId) {
    return new BatchProjection(institutionId);
  }

  static boolean dayFull(@org.jspecify.annotations.Nullable Integer capacity, long occupancy) {
    return capacity != null && occupancy >= capacity;
  }

  private static boolean overlaps(
      Course course,
      Assignment requested,
      Course existing,
      CourseDay day,
      LocalTime start,
      LocalTime end) {
    return academicYearsOverlap(course, existing)
        && day == requested.dayOfWeek()
        && requested.startTime().isBefore(end)
        && start.isBefore(requested.endTime());
  }

  private record Reservation(Course course, Assignment assignment) {}

  public final class BatchProjection {
    private final UUID institution;
    private final Map<UUID, Integer> occupiedDays = new HashMap<>();
    private final Map<UUID, Integer> reservedDays = new HashMap<>();
    private final Map<UUID, Boolean> occupiedSlots = new HashMap<>();
    private final java.util.Set<UUID> reservedSlots = new java.util.HashSet<>();
    private final Map<UUID, List<CourseEnrollmentSchedule>> existing = new HashMap<>();
    private final Map<UUID, List<Reservation>> byStudent = new HashMap<>();

    private BatchProjection(UUID institution) {
      this.institution = institution;
    }

    public List<Integer> reserve(Student student, Course course, List<Assignment> assignments) {
      var booked =
          existing.computeIfAbsent(
              student.getId(), id -> schedules.findActiveByStudent(institution, id));
      var provisional = byStudent.computeIfAbsent(student.getId(), id -> new ArrayList<>());
      var occupancy = new ArrayList<Integer>();
      for (var assignment : assignments) {
        UUID day = assignment.day().getId();
        int count =
            occupiedDays.computeIfAbsent(
                day, id -> schedules.findActiveByDay(institution, id).size());
        boolean slotOccupied =
            assignment.slot() != null
                && (reservedSlots.contains(assignment.slot().getId())
                    || occupiedSlots.computeIfAbsent(
                        assignment.slot().getId(),
                        id -> !schedules.findActiveByIndividualSlot(institution, id).isEmpty()));
        if (dayFull(assignment.day().getCapacity(), count + reservedDays.getOrDefault(day, 0))
            || slotOccupied) {
          throw new EnrollmentValidationException(EnrollmentMessages.COURSE_CAPACITY_EXCEEDED);
        }
        if (booked.stream()
                .anyMatch(
                    current ->
                        overlaps(
                            course,
                            assignment,
                            current.getCourseEnrollment().getCourse(),
                            current.getDayOfWeek(),
                            current.getStartTime(),
                            current.getEndTime()))
            || provisional.stream()
                .anyMatch(
                    current ->
                        overlaps(
                            course,
                            assignment,
                            current.course(),
                            current.assignment().dayOfWeek(),
                            current.assignment().startTime(),
                            current.assignment().endTime()))) {
          throw new EnrollmentValidationException(EnrollmentMessages.COURSE_ASSIGNMENT_CONFLICT);
        }
        occupancy.add(count);
      }
      for (var assignment : assignments) {
        reservedDays.merge(assignment.day().getId(), 1, Integer::sum);
        if (assignment.slot() != null) {
          reservedSlots.add(assignment.slot().getId());
        }
        provisional.add(new Reservation(course, assignment));
      }
      return List.copyOf(occupancy);
    }
  }

  private static boolean academicYearsOverlap(final Course requested, final Course existing) {
    final var requestedStart = requested.getAcademicYear().getStartDate();
    final var requestedEnd = requested.getAcademicYear().getEndDate();
    final var existingStart = existing.getAcademicYear().getStartDate();
    final var existingEnd = existing.getAcademicYear().getEndDate();

    // Missing bounds cannot prove that the years are disjoint.
    return requestedStart == null
        || requestedEnd == null
        || existingStart == null
        || existingEnd == null
        || !requestedEnd.isBefore(existingStart) && !existingEnd.isBefore(requestedStart);
  }
}
