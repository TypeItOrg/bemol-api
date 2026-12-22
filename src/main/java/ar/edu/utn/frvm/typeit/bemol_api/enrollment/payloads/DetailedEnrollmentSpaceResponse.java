package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationCourseStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "courseId",
      "academicSpaceName",
      "academicLevelName",
      "instrumentName",
      "courseStatus"
    })
public record DetailedEnrollmentSpaceResponse(
    UUID courseId,
    String academicSpaceName,
    @Schema(nullable = true) @Nullable String academicLevelName,
    @Schema(nullable = true) @Nullable String instrumentName,
    EnrollmentApplicationCourseStatus courseStatus) {}
