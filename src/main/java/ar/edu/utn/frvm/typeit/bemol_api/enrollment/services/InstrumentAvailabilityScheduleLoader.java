package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassDayRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassScheduleRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseIndividualSlot;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseIndividualSlotRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstrumentAvailabilityReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ActiveSlotAssignmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilitySlotResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentCourseClassRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class InstrumentAvailabilityScheduleLoader {

  private static final Comparator<InstrumentAvailabilitySlotResponse> SLOT_ORDER =
      Comparator.comparingInt(
              (InstrumentAvailabilitySlotResponse slot) -> slot.dayOfWeek().ordinal())
          .thenComparing(slot -> slot.startTime())
          .thenComparing(slot -> slot.endTime());

  private final CourseClassDayRepository courseClassDays;
  private final CourseClassScheduleRepository courseClassSchedules;
  private final CourseIndividualSlotRepository individualSlots;
  private final InstrumentAvailabilityReportRepository reportRepository;

  Map<UUID, ClassAvailability> loadByClassId(
      final UUID institutionId, final List<InstrumentCourseClassRow> classes) {
    if (classes.isEmpty()) {
      return Map.of();
    }

    final Map<UUID, AcademicSpaceFormat> formatByClassId = new HashMap<>();
    for (final var item : classes) {
      formatByClassId.putIfAbsent(item.courseClassId(), item.format());
    }

    final List<UUID> classIds = List.copyOf(formatByClassId.keySet());
    final List<CourseClassDay> days = courseClassDays.findByCourseClass_IdIn(classIds);
    if (days.isEmpty()) {
      return Map.of();
    }

    final List<UUID> dayIds = days.stream().map(day -> day.getId()).toList();
    final List<CourseClassSchedule> schedules = courseClassSchedules.findByDay_IdIn(dayIds);
    final List<UUID> scheduleIds = schedules.stream().map(schedule -> schedule.getId()).toList();
    final Map<UUID, List<CourseIndividualSlot>> slotsBySchedule =
        scheduleIds.isEmpty()
            ? Map.of()
            : individualSlots.findBySchedule_IdIn(scheduleIds).stream()
                .collect(Collectors.groupingBy(slot -> slot.getSchedule().getId()));
    final List<ActiveSlotAssignmentRow> activeAssignments =
        reportRepository.findActiveSlotAssignments(institutionId, dayIds);

    final Map<UUID, ActiveSlotAssignmentRow> assignmentBySlotId = new HashMap<>();
    final Map<UUID, Integer> occupiedByScheduleId = new HashMap<>();
    for (final var assignment : activeAssignments) {
      final UUID slotId = assignment.individualSlotId();
      if (slotId != null) {
        assignmentBySlotId.putIfAbsent(slotId, assignment);
      }
      occupiedByScheduleId.put(
          assignment.scheduleId(),
          occupiedByScheduleId.getOrDefault(assignment.scheduleId(), 0) + 1);
    }

    final Map<UUID, List<CourseClassDay>> daysByClass =
        days.stream().collect(Collectors.groupingBy(day -> day.getCourseClass().getId()));
    final Map<UUID, List<CourseClassSchedule>> schedulesByDay =
        schedules.stream().collect(Collectors.groupingBy(schedule -> schedule.getDay().getId()));

    final Map<UUID, ClassAvailability> result = new HashMap<>();
    for (final var entry : daysByClass.entrySet()) {
      final UUID classId = entry.getKey();
      final AcademicSpaceFormat format =
          formatByClassId.getOrDefault(classId, AcademicSpaceFormat.GRUPAL);
      result.put(
          classId,
          computeClassAvailability(
              format,
              entry.getValue(),
              schedulesByDay,
              slotsBySchedule,
              assignmentBySlotId,
              occupiedByScheduleId));
    }
    return result;
  }

  private static ClassAvailability computeClassAvailability(
      final AcademicSpaceFormat format,
      final List<CourseClassDay> days,
      final Map<UUID, List<CourseClassSchedule>> schedulesByDay,
      final Map<UUID, List<CourseIndividualSlot>> slotsBySchedule,
      final Map<UUID, ActiveSlotAssignmentRow> assignmentBySlotId,
      final Map<UUID, Integer> occupiedByScheduleId) {
    final List<InstrumentAvailabilitySlotResponse> slotResponses = new ArrayList<>();
    int totalCapacity = 0;
    boolean hasCapacity = false;
    int occupiedCapacity = 0;

    for (final var day : days) {
      final var daySchedules = schedulesByDay.getOrDefault(day.getId(), List.of());
      for (final var schedule : daySchedules) {
        final var scheduleSlots = slotsBySchedule.getOrDefault(schedule.getId(), List.of());
        if (format == AcademicSpaceFormat.INDIVIDUAL && !scheduleSlots.isEmpty()) {
          for (final var slot : scheduleSlots) {
            final var assigned = assignmentBySlotId.get(slot.getId());
            final boolean occupied = assigned != null;
            hasCapacity = true;
            totalCapacity += 1;
            if (occupied) {
              occupiedCapacity += 1;
            }
            slotResponses.add(
                new InstrumentAvailabilitySlotResponse(
                    day.getDayOfWeek(),
                    slot.getStartTime(),
                    slot.getEndTime(),
                    occupied,
                    occupied ? 1 : 0,
                    1,
                    occupied ? 0 : 1,
                    assigned != null ? assigned.studentDisplayName() : null));
          }
        } else {
          final int occupiedCount = occupiedByScheduleId.getOrDefault(schedule.getId(), 0);
          final Integer capacity = day.getCapacity();
          final Integer remaining = capacity == null ? null : Math.max(0, capacity - occupiedCount);
          final boolean isFull = capacity != null && occupiedCount >= capacity;
          if (capacity != null) {
            hasCapacity = true;
            totalCapacity += capacity;
          }
          occupiedCapacity += occupiedCount;
          slotResponses.add(
              new InstrumentAvailabilitySlotResponse(
                  day.getDayOfWeek(),
                  schedule.getStartTime(),
                  schedule.getEndTime(),
                  isFull,
                  occupiedCount,
                  capacity,
                  remaining,
                  null));
        }
      }
    }

    slotResponses.sort(SLOT_ORDER);
    final Integer finalTotal = hasCapacity ? totalCapacity : null;
    final Integer finalRemaining =
        finalTotal == null ? null : Math.max(0, finalTotal - occupiedCapacity);
    return new ClassAvailability(finalTotal, occupiedCapacity, finalRemaining, slotResponses);
  }

  record ClassAvailability(
      @Nullable Integer totalCapacity,
      int occupiedCapacity,
      @Nullable Integer remainingCapacity,
      List<InstrumentAvailabilitySlotResponse> slots) {
    static final ClassAvailability EMPTY = new ClassAvailability(null, 0, null, List.of());
  }
}
