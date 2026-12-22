package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequiredCondition;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.AcademicEnrollmentException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(
    requiredProperties = {
      "id",
      "prerequisiteId",
      "requiredStudyPlanSpaceId",
      "requiredAcademicSpaceName",
      "requiredCondition",
      "reason",
      "authorityName",
      "authorizedAt"
    })
public record PrerequisiteExceptionResponse(
    UUID id,
    UUID prerequisiteId,
    UUID requiredStudyPlanSpaceId,
    String requiredAcademicSpaceName,
    RequiredCondition requiredCondition,
    String reason,
    String authorityName,
    Instant authorizedAt) {

  public static PrerequisiteExceptionResponse from(final AcademicEnrollmentException exception) {
    final var space = exception.getRequiredStudyPlanSpace();

    return new PrerequisiteExceptionResponse(
        exception.getId(),
        exception.getPrerequisite().getId(),
        space.getId(),
        space.getAcademicSpace().getName(),
        exception.getRequiredCondition(),
        exception.getReason(),
        exception.getAuthorityName(),
        exception.getAuthorizedAt());
  }
}
