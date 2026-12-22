package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

@Schema(
    requiredProperties = {
      "teacherId",
      "teacherName",
      "documentNumber",
      "classCount",
      "courseCount",
      "uniqueStudentCount",
      "trainingPathNames"
    })
public record TeacherActivitySummaryResponse(
    UUID teacherId,
    String teacherName,
    String documentNumber,
    int classCount,
    int courseCount,
    int uniqueStudentCount,
    List<String> trainingPathNames) {}
