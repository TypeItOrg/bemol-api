package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(requiredProperties = {"student", "achievements"})
public record StudentHistoryResponse(Student student, PaginatedResponse<Achievement> achievements) {
  @Schema(requiredProperties = {"id", "firstName", "lastName", "fileNumber"})
  public record Student(
      UUID id,
      String firstName,
      String lastName,
      @Schema(nullable = true) @Nullable String fileNumber) {}

  @Schema(
      requiredProperties = {
        "spaceId",
        "spaceName",
        "studyPlanName",
        "studyPlanVersion",
        "trainingPathName",
        "academicLevelName",
        "academicLevelNumber",
        "academicYear",
        "academicStatus"
      })
  public record Achievement(
      UUID spaceId,
      String spaceName,
      String studyPlanName,
      int studyPlanVersion,
      String trainingPathName,
      @Schema(nullable = true) @Nullable String academicLevelName,
      @Schema(nullable = true) @Nullable Integer academicLevelNumber,
      int academicYear,
      AcademicEnrollmentStatus academicStatus) {}
}
