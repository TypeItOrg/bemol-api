package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "studentId",
      "studentName",
      "documentNumber",
      "fileNumber",
      "totalCount",
      "regularizedCount",
      "passedCount",
      "promotedCount",
      "items"
    })
public record StudentAcademicTrajectoryResponse(
    UUID studentId,
    String studentName,
    String documentNumber,
    @Schema(nullable = true) @Nullable String fileNumber,
    int totalCount,
    int regularizedCount,
    int passedCount,
    int promotedCount,
    List<StudentAcademicTrajectoryItemResponse> items) {}
