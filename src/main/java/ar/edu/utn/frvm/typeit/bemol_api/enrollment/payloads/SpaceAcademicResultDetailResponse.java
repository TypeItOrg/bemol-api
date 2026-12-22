package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "studyPlanSpaceId",
      "academicSpaceName",
      "trainingPathId",
      "trainingPathName",
      "studyPlanId",
      "studyPlanName",
      "studyPlanVersion",
      "academicLevelId",
      "academicLevelName",
      "approvedCount",
      "regularizedCount",
      "students"
    })
public record SpaceAcademicResultDetailResponse(
    UUID studyPlanSpaceId,
    String academicSpaceName,
    UUID trainingPathId,
    String trainingPathName,
    UUID studyPlanId,
    String studyPlanName,
    int studyPlanVersion,
    @Schema(nullable = true) @Nullable UUID academicLevelId,
    @Schema(nullable = true) @Nullable String academicLevelName,
    int approvedCount,
    int regularizedCount,
    List<SpaceAcademicResultStudentResponse> students) {}
