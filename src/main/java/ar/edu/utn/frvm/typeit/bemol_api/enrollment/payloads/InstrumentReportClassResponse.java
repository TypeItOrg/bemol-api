package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "id",
      "courseId",
      "academicSpaceName",
      "courseClassLabel",
      "studyPlanName",
      "studyPlanVersion",
      "trainingPathName",
      "format",
      "teachers",
      "studentCount",
      "availability",
      "days"
    })
public record InstrumentReportClassResponse(
    UUID id,
    UUID courseId,
    String academicSpaceName,
    String courseClassLabel,
    String studyPlanName,
    int studyPlanVersion,
    String trainingPathName,
    AcademicSpaceFormat format,
    List<String> teachers,
    long studentCount,
    Availability availability,
    List<Day> days) {

  public enum Availability {
    AVAILABLE,
    FULL,
    CLOSED,
    NO_SCHEDULE
  }

  @Schema(requiredProperties = {"dayOfWeek", "capacity", "occupied", "remaining", "schedules"})
  public record Day(
      CourseDay dayOfWeek,
      @Schema(nullable = true) @Nullable Integer capacity,
      int occupied,
      @Schema(nullable = true) @Nullable Integer remaining,
      List<Schedule> schedules) {}

  @Schema(requiredProperties = {"id", "startTime", "endTime", "slots"})
  public record Schedule(UUID id, LocalTime startTime, LocalTime endTime, List<Slot> slots) {}

  @Schema(requiredProperties = {"id", "startTime", "endTime", "occupied", "available"})
  public record Slot(
      UUID id, LocalTime startTime, LocalTime endTime, boolean occupied, boolean available) {}
}
