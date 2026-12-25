package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "id",
      "name",
      "studyPlanName",
      "studyPlanVersion",
      "trainingPathName",
      "academicLevelName",
      "count",
      "regularizedCount"
    })
public record ApprovedSpaceCountResponse(
    UUID id,
    String name,
    String studyPlanName,
    int studyPlanVersion,
    String trainingPathName,
    @Schema(nullable = true) @Nullable String academicLevelName,
    long count,
    long regularizedCount) {}
