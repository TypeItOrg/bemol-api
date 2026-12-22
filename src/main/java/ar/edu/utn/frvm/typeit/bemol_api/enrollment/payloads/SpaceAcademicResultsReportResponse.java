package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(requiredProperties = {"approvedTotal", "regularizedTotal", "spaces", "availableLevels"})
public record SpaceAcademicResultsReportResponse(
    int approvedTotal,
    int regularizedTotal,
    List<SpaceAcademicResultSummaryResponse> spaces,
    List<SpaceAcademicResultLevelOptionResponse> availableLevels) {}
