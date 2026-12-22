package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PersonEducationFallbackRow(
    UUID personId,
    @Nullable Boolean currentlyStudying,
    @Nullable EducationLevel educationLevel,
    @Nullable Boolean secondaryCompleted,
    Instant createdAt) {}
