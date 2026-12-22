package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "enrollmentId",
      "studentId",
      "studentName",
      "documentNumber",
      "fileNumber",
      "status",
      "academicStatus"
    })
public record InstrumentAvailabilityStudentResponse(
    UUID enrollmentId,
    UUID studentId,
    String studentName,
    String documentNumber,
    @Schema(nullable = true) @Nullable String fileNumber,
    CourseEnrollmentStatus status,
    AcademicEnrollmentStatus academicStatus) {}
