package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseIndividualSlot;
import java.util.List;
import org.jspecify.annotations.Nullable;

record CourseClassDayCapacity(
    CourseClassDay day, boolean individual, int occupied, List<Schedule> schedules) {

  record Schedule(CourseClassSchedule range, List<Slot> slots) {}

  record Slot(CourseIndividualSlot time, boolean occupied) {}

  boolean reachesDailyLimit() {
    final var limit = day.getCapacity();
    return limit != null && occupied >= limit;
  }

  boolean hasCapacity() {
    return !schedules.isEmpty() && !reachesDailyLimit() && (!individual || freeSlots() > 0);
  }

  @Nullable Integer capacity() {
    final var limit = day.getCapacity();
    if (!individual) {
      return limit;
    }

    final int slots = schedules.stream().mapToInt(schedule -> schedule.slots().size()).sum();
    return limit == null ? slots : Math.min(slots, limit);
  }

  @Nullable Integer remaining(final boolean open) {
    final var limit = day.getCapacity();
    if (!individual && limit == null) {
      return null;
    }
    if (!open || schedules.isEmpty()) {
      return 0;
    }

    final int remainingByLimit = limit == null ? Integer.MAX_VALUE : Math.max(0, limit - occupied);
    return individual ? Math.min(freeSlots(), remainingByLimit) : remainingByLimit;
  }

  private int freeSlots() {
    return Math.toIntExact(
        schedules.stream()
            .flatMap(schedule -> schedule.slots().stream())
            .filter(slot -> !slot.occupied())
            .count());
  }
}
