package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.RecordedSex;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "year",
      "asOf",
      "ageDate",
      "startDate",
      "endDate",
      "trainingPath",
      "level",
      "applications"
    })
public record ApplicationReportResponse(
    int year,
    Instant asOf,
    LocalDate ageDate,
    @Schema(nullable = true) @Nullable LocalDate startDate,
    LocalDate endDate,
    String trainingPath,
    String level,
    PaginatedResponse<Row> applications) {

  @Schema(
      requiredProperties = {
        "id",
        "firstName",
        "lastName",
        "documentNumber",
        "age",
        "recordedSex",
        "nationality",
        "secondaryCompleted",
        "trainingPath",
        "preferredShift",
        "mediaConsent",
        "status",
        "associations"
      })
  public record Row(
      UUID id,
      String firstName,
      String lastName,
      String documentNumber,
      @Schema(nullable = true) @Nullable Integer age,
      @Schema(nullable = true) @Nullable RecordedSex recordedSex,
      @Schema(nullable = true) @Nullable String nationality,
      @Schema(nullable = true) @Nullable Boolean secondaryCompleted,
      String trainingPath,
      @Schema(nullable = true) @Nullable String preferredShift,
      @Schema(nullable = true) @Nullable Boolean mediaConsent,
      EnrollmentApplicationStatus status,
      List<Association> associations) {}

  @Schema(
      requiredProperties = {
        "id",
        "spaceName",
        "levelName",
        "planName",
        "planVersion",
        "instrumentName"
      })
  public record Association(
      UUID id,
      String spaceName,
      @Schema(nullable = true) @Nullable String levelName,
      String planName,
      int planVersion,
      @Schema(nullable = true) @Nullable String instrumentName) {}

  @Schema(requiredProperties = {"id", "name"})
  public record Level(UUID id, String name) {}
}
