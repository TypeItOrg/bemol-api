package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.CurrentPrincipal;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataImportAccess {
  private final ScopedAuthorizationService authorization;

  public JwtAuthenticatedUser require(ImportType type, UUID institution) {
    var user =
        CurrentPrincipal.requireInstitutionalUser(
            SecurityContextHolder.getContext().getAuthentication());
    var permissions = authorization.freshPermissions();
    if (!user.institutionId().equals(institution)
        || user.delegated()
        || !permissions.contains(type.getPermission())
        || !permissions.containsAll(type.getPermission().requiredPermissions())) {
      throw forbidden();
    }
    if (type == ImportType.PEOPLE_STUDENTS) {
      for (var permission :
          new PermissionCode[] {
            PermissionCode.PEOPLE_STUDENT_IMPORT,
            PermissionCode.INSTITUTION_PERSON_CREATE,
            PermissionCode.INSTITUTION_ROLE_ASSIGN
          }) {
        if (!authorization.access(permission).institutional()) {
          throw forbidden();
        }
      }
    } else {
      var scopes =
          authorization
              .access(PermissionCode.COURSE_ENROLLMENT_IMPORT)
              .intersect(authorization.access(PermissionCode.COURSE_ENROLLMENT_CREATE));
      if (!scopes.institutional() && scopes.trainingPathIds().isEmpty()) {
        throw forbidden();
      }
    }
    return user;
  }

  private AccessDeniedException forbidden() {
    return new AccessDeniedException("No tenés permisos para este tipo de importación.");
  }
}
