package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "studentId",
      "studentName",
      "documentNumber",
      "fileNumber",
      "academicStatus",
      "academicYear",
      "resolvedAt"
    })
public record SpaceAcademicResultStudentResponse(
    UUID studentId,
    String studentName,
    String documentNumber,
    @Schema(nullable = true) @Nullable String fileNumber,
    AcademicEnrollmentStatus academicStatus,
    int academicYear,
    @Schema(nullable = true) @Nullable Instant resolvedAt) {}
