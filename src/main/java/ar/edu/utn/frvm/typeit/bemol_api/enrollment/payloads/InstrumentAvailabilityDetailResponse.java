package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "instrumentId",
      "instrumentName",
      "academicYear",
      "classCount",
      "courseCount",
      "uniqueStudentCount",
      "totalCapacity",
      "occupiedCapacity",
      "remainingCapacity",
      "classes"
    })
public record InstrumentAvailabilityDetailResponse(
    UUID instrumentId,
    String instrumentName,
    int academicYear,
    int classCount,
    int courseCount,
    int uniqueStudentCount,
    @Schema(nullable = true) @Nullable Integer totalCapacity,
    int occupiedCapacity,
    @Schema(nullable = true) @Nullable Integer remainingCapacity,
    List<InstrumentAvailabilityClassResponse> classes) {}
