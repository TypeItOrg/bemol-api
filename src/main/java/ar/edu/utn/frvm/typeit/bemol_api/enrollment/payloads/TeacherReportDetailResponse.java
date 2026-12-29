package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

@Schema(requiredProperties = {"teacher", "enrollments", "selectedClass"})
public record TeacherReportDetailResponse(
    TeacherStudentCountResponse teacher,
    PaginatedResponse<InstrumentReportEnrollmentResponse> enrollments,
    @Schema(nullable = true) @Nullable ReportSelectedClassResponse selectedClass) {}
