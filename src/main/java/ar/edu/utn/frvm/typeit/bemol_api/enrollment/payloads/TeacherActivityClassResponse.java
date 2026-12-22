package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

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
      "trainingPathId",
      "trainingPathName",
      "studyPlanName",
      "studyPlanVersion",
      "academicLevelName",
      "instrumentName",
      "academicYear",
      "sharedTeacherNames",
      "schedules",
      "studentCount",
      "students"
    })
public record TeacherActivityClassResponse(
    UUID courseClassId,
    UUID courseId,
    String classLabel,
    String academicSpaceName,
    UUID trainingPathId,
    String trainingPathName,
    String studyPlanName,
    int studyPlanVersion,
    @Schema(nullable = true) @Nullable String academicLevelName,
    @Schema(nullable = true) @Nullable String instrumentName,
    int academicYear,
    List<String> sharedTeacherNames,
    List<TeacherActivityScheduleResponse> schedules,
    int studentCount,
    List<TeacherActivityStudentResponse> students) {}
