package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Schema(
    requiredProperties = {
      "year",
      "trainingPath",
      "level",
      "startDate",
      "endDate",
      "asOf",
      "ageRanges",
      "totalStudents",
      "groups"
    })
public record DemographicReportResponse(
    int year,
    String trainingPath,
    String level,
    LocalDate startDate,
    LocalDate endDate,
    Instant asOf,
    String ageRanges,
    long totalStudents,
    List<Group> groups) {

  @Schema(requiredProperties = {"title", "counts"})
  public record Group(String title, List<Count> counts) {}

  @Schema(requiredProperties = {"label", "students"})
  public record Count(String label, long students) {}
}
