package ar.edu.utn.frvm.typeit.boero_api.auth.filters;

import ar.edu.utn.frvm.typeit.boero_api.authorization.enums.AccountType;
import java.util.UUID;
import lombok.Builder;

@Builder
public record JwtAuthenticatedUser(
    UUID userId,
    UUID personId,
    String documentNumber,
    UUID institutionId,
    UUID sessionId,
    String tokenId)
    implements JwtPrincipal {

  @Override
  public AccountType accountType() {
    return AccountType.INSTITUTION;
  }

  @Override
  public String getName() {
    return documentNumber;
  }
}
