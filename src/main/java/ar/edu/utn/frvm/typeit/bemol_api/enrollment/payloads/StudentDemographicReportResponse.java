package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

@Schema(
    requiredProperties = {
      "academicYear",
      "referenceDate",
      "totalUniqueStudents",
      "highlights",
      "byLevel",
      "bySex",
      "byNationality",
      "bySecondaryEducation",
      "byAgeRange",
      "availableLevels"
    })
public record StudentDemographicReportResponse(
    int academicYear,
    LocalDate referenceDate,
    int totalUniqueStudents,
    DemographicHighlightsResponse highlights,
    List<DemographicCountItemResponse> byLevel,
    List<DemographicCountItemResponse> bySex,
    List<DemographicCountItemResponse> byNationality,
    List<DemographicCountItemResponse> bySecondaryEducation,
    List<DemographicCountItemResponse> byAgeRange,
    List<DemographicLevelOptionResponse> availableLevels) {}
