package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "courseClassId",
      "courseId",
      "classLabel",
      "academicSpaceName",
      "format",
      "trainingPathId",
      "trainingPathName",
      "studyPlanName",
      "studyPlanVersion",
      "academicLevelName",
      "teacherNames",
      "totalCapacity",
      "occupiedCapacity",
      "remainingCapacity",
      "slots",
      "studentCount",
      "students"
    })
public record InstrumentAvailabilityClassResponse(
    UUID courseClassId,
    UUID courseId,
    String classLabel,
    String academicSpaceName,
    AcademicSpaceFormat format,
    UUID trainingPathId,
    String trainingPathName,
    String studyPlanName,
    int studyPlanVersion,
    @Schema(nullable = true) @Nullable String academicLevelName,
    List<String> teacherNames,
    @Schema(nullable = true) @Nullable Integer totalCapacity,
    int occupiedCapacity,
    @Schema(nullable = true) @Nullable Integer remainingCapacity,
    List<InstrumentAvailabilitySlotResponse> slots,
    int studentCount,
    List<InstrumentAvailabilityStudentResponse> students) {}
