package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollmentSchedule;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalTime;
import org.jspecify.annotations.Nullable;

@Schema(requiredProperties = {"dayOfWeek", "startTime", "endTime", "releasedAt"})
public record InstrumentReportScheduleResponse(
    String dayOfWeek,
    LocalTime startTime,
    LocalTime endTime,
    @Schema(nullable = true) @Nullable Instant releasedAt) {
  public static InstrumentReportScheduleResponse from(CourseEnrollmentSchedule schedule) {
    return new InstrumentReportScheduleResponse(
        schedule.getDayOfWeek().name(),
        schedule.getStartTime(),
        schedule.getEndTime(),
        schedule.getReleasedAt());
  }
}
