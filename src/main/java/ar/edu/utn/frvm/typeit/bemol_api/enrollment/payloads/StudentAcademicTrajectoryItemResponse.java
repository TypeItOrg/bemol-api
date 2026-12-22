package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "studyPlanId",
      "studyPlanName",
      "studyPlanVersion",
      "trainingPathId",
      "trainingPathName",
      "studyPlanSpaceId",
      "academicSpaceName",
      "academicLevelName",
      "instrumentName",
      "academicStatus",
      "academicYear",
      "resolvedAt"
    })
public record StudentAcademicTrajectoryItemResponse(
    UUID studyPlanId,
    String studyPlanName,
    int studyPlanVersion,
    UUID trainingPathId,
    String trainingPathName,
    UUID studyPlanSpaceId,
    String academicSpaceName,
    @Schema(nullable = true) @Nullable String academicLevelName,
    @Schema(nullable = true) @Nullable String instrumentName,
    AcademicEnrollmentStatus academicStatus,
    int academicYear,
    @Schema(nullable = true) @Nullable Instant resolvedAt) {}
