package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicYearStatus;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassTeacherRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollmentSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentScheduleRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstitutionalAcademicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportEnrollmentResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportScheduleResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class AcademicReportClassDetailService {
  private final InstitutionalAcademicReportRepository reports;
  private final CourseEnrollmentScheduleRepository schedules;
  private final CourseClassTeacherRepository teachers;
  private final CourseCapacityService capacity;

  record Scope(
      UUID institutionId,
      UUID academicYearId,
      @Nullable UUID instrumentId,
      @Nullable UUID teacherId,
      boolean allPaths,
      Set<UUID> paths) {}

  record Roster(
      PaginatedResponse<InstrumentReportEnrollmentResponse> enrollments,
      @Nullable String selectedClassLabel) {}

  Roster roster(
      final Scope scope,
      final @Nullable UUID classId,
      final @Nullable CourseEnrollmentStatus status,
      final @Nullable AcademicEnrollmentStatus academicStatus,
      final Pageable pageable) {
    final var selectedClassLabel = resolveClassLabel(scope, classId);
    final var page =
        reports.findReportEnrollments(
            scope.institutionId(),
            scope.academicYearId(),
            scope.instrumentId(),
            scope.teacherId(),
            classId,
            status,
            academicStatus,
            scope.allPaths(),
            scope.paths(),
            pageable);
    final var ids = page.getContent().stream().map(enrollment -> enrollment.getId()).toList();
    final var assignments =
        ids.isEmpty()
            ? List.<CourseEnrollmentSchedule>of()
            : schedules.findByCourseEnrollment_IdIn(ids);
    final var schedulesByEnrollment =
        assignments.stream()
            .collect(
                Collectors.groupingBy(
                    assignment -> assignment.getCourseEnrollment().getId(),
                    Collectors.mapping(
                        InstrumentReportScheduleResponse::from, Collectors.toList())));
    final var rows =
        page.map(
            enrollment ->
                InstrumentReportEnrollmentResponse.from(
                    enrollment, schedulesByEnrollment.getOrDefault(enrollment.getId(), List.of())));

    return new Roster(PaginatedResponse.from(rows), selectedClassLabel);
  }

  PaginatedResponse<InstrumentReportClassResponse> classes(
      final Scope scope, final Pageable pageable) {
    final var page =
        reports.findReportClasses(
            scope.institutionId(),
            scope.academicYearId(),
            scope.instrumentId(),
            scope.teacherId(),
            null,
            scope.allPaths(),
            scope.paths(),
            pageable);
    if (page.isEmpty()) {
      return new PaginatedResponse<>(
          List.of(),
          page.getNumber(),
          page.getSize(),
          page.getTotalElements(),
          page.getTotalPages());
    }

    final var ids = page.getContent().stream().map(CourseClass::getId).toList();
    final var teachersByClass =
        teachers.findByCourseClass_IdIn(ids).stream()
            .collect(
                Collectors.groupingBy(
                    assignment -> assignment.getCourseClass().getId(),
                    Collectors.mapping(
                        assignment ->
                            assignment.getPerson().getFirstName()
                                + " "
                                + assignment.getPerson().getLastName(),
                        Collectors.toList())));
    final var counts =
        reports.countEffectiveStudentsByClass(scope.institutionId(), ids).stream()
            .collect(
                Collectors.toMap(
                    InstitutionalAcademicReportRepository.ClassStudentCount::getClassId,
                    InstitutionalAcademicReportRepository.ClassStudentCount::getStudentCount));
    final var capacityByClass =
        capacity.readClassCapacity(scope.institutionId(), page.getContent());

    return PaginatedResponse.from(
        page.map(
            courseClass ->
                classResponse(
                    courseClass,
                    teachersByClass.getOrDefault(courseClass.getId(), List.of()).stream()
                        .sorted()
                        .toList(),
                    counts.getOrDefault(courseClass.getId(), 0L),
                    capacityByClass.getOrDefault(courseClass.getId(), List.of()))));
  }

  private @Nullable String resolveClassLabel(final Scope scope, final @Nullable UUID classId) {
    if (classId == null) {
      return null;
    }

    final var courseClass =
        reports
            .findReportClasses(
                scope.institutionId(),
                scope.academicYearId(),
                scope.instrumentId(),
                scope.teacherId(),
                classId,
                scope.allPaths(),
                scope.paths(),
                PageRequest.of(0, 1))
            .stream()
            .findFirst()
            .orElseThrow(ScopedResourceNotFoundException::new);

    return courseClass.getCourse().getAcademicSpace().getName() + " · " + courseClass.displayName();
  }

  private InstrumentReportClassResponse classResponse(
      final CourseClass courseClass,
      final List<String> teachers,
      final long studentCount,
      final List<CourseClassDayCapacity> days) {
    final var course = courseClass.getCourse();
    final var space = course.getAcademicSpace();
    final var plan = course.getStudyPlan();
    final boolean open =
        course.isActive() && course.getAcademicYear().getStatus() != AcademicYearStatus.CLOSED;

    return new InstrumentReportClassResponse(
        courseClass.getId(),
        course.getId(),
        space.getName(),
        courseClass.displayName(),
        plan.getName(),
        plan.getVersionNumber(),
        plan.getTrainingPath().getName(),
        space.getFormat(),
        teachers,
        studentCount,
        availability(open, days),
        days.stream().map(day -> dayResponse(day, open)).toList());
  }

  private InstrumentReportClassResponse.Availability availability(
      final boolean open, final List<CourseClassDayCapacity> days) {
    if (!open) {
      return InstrumentReportClassResponse.Availability.CLOSED;
    }
    final boolean scheduled =
        days.stream()
            .anyMatch(
                day ->
                    day.schedules().stream()
                        .anyMatch(schedule -> !day.individual() || !schedule.slots().isEmpty()));
    if (!scheduled) {
      return InstrumentReportClassResponse.Availability.NO_SCHEDULE;
    }

    return days.stream().anyMatch(CourseClassDayCapacity::hasCapacity)
        ? InstrumentReportClassResponse.Availability.AVAILABLE
        : InstrumentReportClassResponse.Availability.FULL;
  }

  private InstrumentReportClassResponse.Day dayResponse(
      final CourseClassDayCapacity day, final boolean open) {
    final boolean canAssignSlot = open && !day.reachesDailyLimit();
    final var ranges =
        day.schedules().stream()
            .map(
                schedule ->
                    new InstrumentReportClassResponse.Schedule(
                        schedule.range().getId(),
                        schedule.range().getStartTime(),
                        schedule.range().getEndTime(),
                        schedule.slots().stream()
                            .map(
                                slot ->
                                    new InstrumentReportClassResponse.Slot(
                                        slot.time().getId(),
                                        slot.time().getStartTime(),
                                        slot.time().getEndTime(),
                                        slot.occupied(),
                                        canAssignSlot && !slot.occupied()))
                            .toList()))
            .toList();

    return new InstrumentReportClassResponse.Day(
        day.day().getDayOfWeek(), day.capacity(), day.occupied(), day.remaining(open), ranges);
  }
}
