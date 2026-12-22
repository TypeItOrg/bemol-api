package ar.edu.utn.frvm.typeit.bemol_api.institutional.services;

import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.InvalidPublicSubdomainException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.PublicSubdomainAlreadyExistsException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.InstitutionRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/** Reports a subdomain taken or rejected by the database as an error of that field. */
final class PublicSubdomainWriter {
  private PublicSubdomainWriter() {}

  static Institution save(final InstitutionRepository institutions, final Institution institution) {
    try {
      return institutions.saveAndFlush(institution);
    } catch (final DataIntegrityViolationException exception) {
      for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
        if (cause instanceof ConstraintViolationException violation) {
          final String constraint = violation.getConstraintName();
          if ("institutions_public_subdomain_unique".equals(constraint)) {
            throw new PublicSubdomainAlreadyExistsException();
          }
          if ("institutions_public_subdomain_dns_check".equals(constraint)
              || "institutions_public_subdomain_reserved_check".equals(constraint)) {
            throw new InvalidPublicSubdomainException();
          }
        }
      }
      throw exception;
    }
  }
}
