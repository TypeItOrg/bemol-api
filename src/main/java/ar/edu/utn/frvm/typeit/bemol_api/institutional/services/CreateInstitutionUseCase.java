package ar.edu.utn.frvm.typeit.bemol_api.institutional.services;

import ar.edu.utn.frvm.typeit.bemol_api.audit.enums.AuditOrigin;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditChangeDetails;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditEventRecorder;
import ar.edu.utn.frvm.typeit.bemol_api.audit.snapshot.AuditSnapshot;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.InstitutionRoleProvisioner;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.audit.InstitutionalAuditAction;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.CityNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.PublicSubdomainAlreadyExistsException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.CityRepository;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.InstitutionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.InstitutionDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.requests.CreateInstitutionRequest;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.validation.PublicSubdomainPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateInstitutionUseCase {

  private final CityRepository cityRepository;
  private final InstitutionRepository institutionRepository;
  private final InstitutionRoleProvisioner institutionRoleProvisioner;
  private final AuditEventRecorder auditEventRecorder;

  @Transactional
  public InstitutionDetailResponse execute(CreateInstitutionRequest request) {
    var city = cityRepository.findById(request.cityId()).orElseThrow(CityNotFoundException::new);

    PublicSubdomainPolicy.validate(request.publicSubdomain());
    if (institutionRepository.existsByPublicSubdomain(request.publicSubdomain())) {
      throw new PublicSubdomainAlreadyExistsException();
    }

    Institution institution =
        Institution.builder()
            .name(request.name())
            .city(city)
            .street(request.street())
            .number(request.number())
            .neighborhood(request.neighborhood())
            .additionalInfo(request.additionalInfo())
            .phoneNumber(request.phoneNumber())
            .email(request.email())
            .active(request.active())
            .build();

    institution.changeShortName(request.shortName());
    institution.changePublicSubdomain(request.publicSubdomain());

    Institution saved = PublicSubdomainWriter.save(institutionRepository, institution);
    institutionRoleProvisioner.provision(saved);

    InstitutionDetailResponse response =
        institutionRepository
            .findWithLocationById(saved.getId())
            .map(InstitutionDetailResponse::from)
            .orElseThrow();

    auditEventRecorder.recordCurrentActor(
        saved,
        null,
        InstitutionalAuditAction.INSTITUTION_CREATED,
        Institution.AUDIT_TYPE,
        saved.getId(),
        AuditOrigin.administration(),
        AuditChangeDetails.change(saved.getName(), AuditSnapshot.empty(), saved.auditSnapshot()));

    log.info("[Institution] Created successfully, institutionId: {}", saved.getId());
    return response;
  }
}
