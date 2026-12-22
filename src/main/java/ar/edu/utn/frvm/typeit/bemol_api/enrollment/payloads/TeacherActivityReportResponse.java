package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(requiredProperties = {"academicYear", "teacherCount", "totalClasses", "teachers"})
public record TeacherActivityReportResponse(
    int academicYear,
    int teacherCount,
    int totalClasses,
    List<TeacherActivitySummaryResponse> teachers) {}
