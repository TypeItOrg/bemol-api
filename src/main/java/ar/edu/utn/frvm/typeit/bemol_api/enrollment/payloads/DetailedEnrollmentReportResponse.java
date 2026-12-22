package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "reportDate",
      "academicYear",
      "totalApplications",
      "availableLevels",
      "applications"
    })
public record DetailedEnrollmentReportResponse(
    LocalDate reportDate,
    @Schema(nullable = true) @Nullable Integer academicYear,
    int totalApplications,
    List<DetailedEnrollmentLevelOptionResponse> availableLevels,
    List<DetailedEnrollmentRowResponse> applications) {}
