package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(requiredProperties = {"cycle", "history", "teachers", "approvedSpaces"})
public record InstitutionalAcademicReportResponse(
    AcademicCycleActivityResponse cycle,
    List<AcademicCycleActivityResponse> history,
    List<AcademicReportCountResponse> teachers,
    List<AcademicReportCountResponse> approvedSpaces) {}
