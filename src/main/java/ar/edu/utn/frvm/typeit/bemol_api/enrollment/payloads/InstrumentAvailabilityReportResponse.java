package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(
    requiredProperties = {"academicYear", "instrumentCount", "totalUniqueStudents", "instruments"})
public record InstrumentAvailabilityReportResponse(
    int academicYear,
    int instrumentCount,
    int totalUniqueStudents,
    List<InstrumentAvailabilitySummaryResponse> instruments) {}
