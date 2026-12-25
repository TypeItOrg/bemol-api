package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CoursePrerequisiteDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "id",
      "personId",
      "studentId",
      "courseId",
      "studyPlanSpaceId",
      "applicationId",
      "selectionId",
      "enrollmentId",
      "requirements",
      "reason",
      "authorityPersonId",
      "authorityName",
      "authorizedAt"
    })
public record PrerequisiteOverrideResponse(
    UUID id,
    UUID personId,
    @Schema(nullable = true) @Nullable UUID studentId,
    UUID courseId,
    UUID studyPlanSpaceId,
    @Schema(nullable = true) @Nullable UUID applicationId,
    @Schema(nullable = true) @Nullable UUID selectionId,
    @Schema(nullable = true) @Nullable UUID enrollmentId,
    List<AcademicRequirementResponse> requirements,
    String reason,
    UUID authorityPersonId,
    @Schema(nullable = true) @Nullable String authorityName,
    Instant authorizedAt) {

  public static PrerequisiteOverrideResponse from(
      final CoursePrerequisiteDecision entry, final @Nullable String authorityName) {
    return new PrerequisiteOverrideResponse(
        entry.getId(),
        entry.getPersonId(),
        entry.getStudentId(),
        entry.getCourseId(),
        entry.getStudyPlanSpaceId(),
        entry.getApplicationId(),
        entry.getSelectionId(),
        entry.getEnrollmentId(),
        entry.getRequirements(),
        entry.getReason(),
        entry.getAuthorityPersonId(),
        authorityName,
        entry.getAuthorizedAt());
  }
}
