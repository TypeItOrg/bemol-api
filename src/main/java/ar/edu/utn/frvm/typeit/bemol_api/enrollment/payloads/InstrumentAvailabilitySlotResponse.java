package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalTime;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "dayOfWeek",
      "startTime",
      "endTime",
      "occupied",
      "occupiedCount",
      "capacity",
      "remainingCapacity",
      "studentName"
    })
public record InstrumentAvailabilitySlotResponse(
    CourseDay dayOfWeek,
    LocalTime startTime,
    LocalTime endTime,
    boolean occupied,
    int occupiedCount,
    @Schema(nullable = true) @Nullable Integer capacity,
    @Schema(nullable = true) @Nullable Integer remainingCapacity,
    @Schema(nullable = true) @Nullable String studentName) {}
