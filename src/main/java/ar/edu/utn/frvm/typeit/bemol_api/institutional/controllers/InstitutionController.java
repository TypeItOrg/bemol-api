package ar.edu.utn.frvm.typeit.bemol_api.institutional.controllers;

import ar.edu.utn.frvm.typeit.bemol_api.common.storage.PresignedDownloadResponse;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.InstitutionDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.InstitutionPublicAccessResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.services.GetInstitutionUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.services.InstitutionLogoUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.services.ResolveInstitutionPublicAccessUseCase;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/institutions")
@RequiredArgsConstructor
public class InstitutionController {

  private final GetInstitutionUseCase getInstitutionUseCase;
  private final ResolveInstitutionPublicAccessUseCase resolvePublicAccess;
  private final InstitutionLogoUseCase logos;

  @GetMapping(value = "/by-subdomain/{name}", version = Version.V1)
  public InstitutionPublicAccessResponse resolve(@PathVariable final String name) {
    return resolvePublicAccess.execute(name);
  }

  @GetMapping(value = "/{id}/logo", version = Version.V1)
  public PresignedDownloadResponse logo(@PathVariable final UUID id) {
    return logos.get(id);
  }

  @GetMapping(value = "/{id}", version = Version.V1)
  public InstitutionDetailResponse get(@PathVariable UUID id) {
    return getInstitutionUseCase.execute(id);
  }
}
