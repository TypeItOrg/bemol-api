package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalTime;

@Schema(requiredProperties = {"dayOfWeek", "startTime", "endTime"})
public record TeacherActivityScheduleResponse(
    CourseDay dayOfWeek, LocalTime startTime, LocalTime endTime) {}
