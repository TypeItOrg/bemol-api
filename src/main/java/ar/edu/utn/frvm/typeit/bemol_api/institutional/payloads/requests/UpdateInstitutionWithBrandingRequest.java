package ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.requests;

import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.InstitutionMessages;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

public record UpdateInstitutionWithBrandingRequest(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Valid
        UpdateInstitutionRequest institution,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = InstitutionMessages.PUBLIC_SUBDOMAIN_REQUIRED)
        String publicSubdomain,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LogoIntent logoIntent,
    @Schema(nullable = true) @Valid @Nullable ConfirmInstitutionLogoUploadRequest logo) {
  public UpdateInstitutionWithBrandingRequest(
      final UpdateInstitutionRequest institution,
      final String publicSubdomain,
      final LogoIntent logoIntent) {
    this(institution, publicSubdomain, logoIntent, null);
  }

  public enum LogoIntent {
    KEEP,
    REPLACE,
    REMOVE
  }
}
