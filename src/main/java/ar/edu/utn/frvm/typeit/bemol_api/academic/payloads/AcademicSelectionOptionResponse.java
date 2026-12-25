package ar.edu.utn.frvm.typeit.bemol_api.academic.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Instrument;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "id",
      "name",
      "year",
      "trainingPathId",
      "trainingPathName",
      "versionNumber",
      "type",
      "format",
      "instrumental"
    })
public record AcademicSelectionOptionResponse(
    UUID id,
    String name,
    @Schema(nullable = true) @Nullable Integer year,
    @Schema(nullable = true) @Nullable UUID trainingPathId,
    @Schema(nullable = true) @Nullable String trainingPathName,
    @Schema(nullable = true) @Nullable Integer versionNumber,
    @Schema(nullable = true) @Nullable String type,
    @Schema(nullable = true) @Nullable String format,
    @Schema(nullable = true) @Nullable Boolean instrumental) {

  public static AcademicSelectionOptionResponse from(Object value) {
    if (value instanceof StudyPlan item) {
      return new AcademicSelectionOptionResponse(
          item.getId(),
          item.getName(),
          null,
          item.getTrainingPath().getId(),
          item.getTrainingPath().getName(),
          item.getVersionNumber(),
          null,
          null,
          null);
    }
    if (value instanceof TrainingPath item) {
      return new AcademicSelectionOptionResponse(
          item.getId(), item.getName(), null, item.getId(), item.getName(), null, null, null, null);
    }
    if (value instanceof AcademicYear item) {
      return new AcademicSelectionOptionResponse(
          item.getId(),
          String.valueOf(item.getYear()),
          item.getYear(),
          null,
          null,
          null,
          null,
          null,
          null);
    }
    if (value instanceof AcademicSpace item) {
      return new AcademicSelectionOptionResponse(
          item.getId(),
          item.getName(),
          null,
          null,
          null,
          null,
          item.getType().name(),
          item.getFormat().name(),
          item.isInstrumental());
    }
    final var item = (Instrument) value;
    return new AcademicSelectionOptionResponse(
        item.getId(), item.getName(), null, null, null, null, null, null, null);
  }
}
