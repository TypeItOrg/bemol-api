package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicReportSection;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "sections",
      "cycle",
      "history",
      "teachers",
      "approvedSpaces",
      "instruments"
    })
public record InstitutionalAcademicReportResponse(
    List<AcademicReportSection> sections,
    @Schema(nullable = true) @Nullable AcademicCycleActivityResponse cycle,
    @Schema(nullable = true) @Nullable List<AcademicCycleActivityResponse> history,
    @Schema(nullable = true) @Nullable List<TeacherStudentCountResponse> teachers,
    @Schema(nullable = true) @Nullable List<ApprovedSpaceCountResponse> approvedSpaces,
    @Schema(nullable = true) @Nullable List<InstrumentEnrollmentCountResponse> instruments) {}
