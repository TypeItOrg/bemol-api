package ar.edu.utn.frvm.typeit.bemol_api.institutional.services;

import ar.edu.utn.frvm.typeit.bemol_api.audit.enums.AuditOrigin;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditChangeDetails;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditEventRecorder;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.audit.InstitutionalAuditAction;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.InstitutionNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.PublicSubdomainAlreadyExistsException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.InstitutionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.InstitutionDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.validation.PublicSubdomainPolicy;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UpdateInstitutionPublicAccessUseCase {
  private final InstitutionRepository institutions;
  private final AuditEventRecorder auditEventRecorder;

  @Transactional
  public InstitutionDetailResponse execute(final UUID id, final String name) {
    final var institution =
        institutions.findByIdForUpdate(id).orElseThrow(InstitutionNotFoundException::new);
    PublicSubdomainPolicy.validate(name);
    if (institutions.existsByPublicSubdomainAndIdNot(name, id)) {
      throw new PublicSubdomainAlreadyExistsException();
    }
    final var before = institution.publicAccessAuditSnapshot();
    institution.changePublicSubdomain(name);
    PublicSubdomainWriter.save(institutions, institution);
    final var after = institution.publicAccessAuditSnapshot();
    if (!before.equals(after)) {
      auditEventRecorder.recordCurrentActor(
          institution,
          null,
          InstitutionalAuditAction.INSTITUTION_PUBLIC_ACCESS_CHANGED,
          Institution.AUDIT_TYPE,
          id,
          AuditOrigin.administration(),
          AuditChangeDetails.change(institution.getName(), before, after));
    }
    return InstitutionDetailResponse.from(institution);
  }
}
