package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(requiredProperties = {"selectionId", "eligibility", "decisions"})
public record ApplicationPrerequisiteOverrideContext(
    @Schema(nullable = true) @Nullable UUID selectionId,
    AcademicEligibilityResponse eligibility,
    List<PrerequisiteOverrideResponse> decisions) {}
