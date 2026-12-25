package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceResultCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record SpaceResultQuery(
    @NotNull UUID academicYearId,
    @Nullable UUID trainingPathId,
    @Nullable UUID studyPlanId,
    @Nullable UUID levelId,
    @Nullable UUID spaceId,
    @Nullable SpaceResultCategory category,
    @Size(max = 100) @Nullable String search) {}
