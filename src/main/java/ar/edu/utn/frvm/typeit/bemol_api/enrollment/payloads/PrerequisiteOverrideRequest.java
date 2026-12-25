package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

public record PrerequisiteOverrideRequest(
    @NotNull UUID requestId,
    @NotEmpty Set<@NotNull UUID> prerequisiteIds,
    @NotBlank @Size(max = 1000) String reason) {}
