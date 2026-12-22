package ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.PersonAccessInvitation;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(requiredProperties = {"status", "invitation"})
public record OwnAccessResponse(
    String status, @Nullable @Schema(nullable = true) Invitation invitation) {
  public OwnAccessResponse(final String status) {
    this(status, null);
  }

  @Schema(
      requiredProperties = {
        "id",
        "status",
        "purpose",
        "issuerKind",
        "issuerId",
        "issuerName",
        "issuedAt",
        "expiresAt",
        "usedAt",
        "cancelledAt",
        "mailOutcome"
      })
  public record Invitation(
      UUID id,
      String status,
      String purpose,
      String issuerKind,
      UUID issuerId,
      String issuerName,
      Instant issuedAt,
      Instant expiresAt,
      @Nullable @Schema(nullable = true) Instant usedAt,
      @Nullable @Schema(nullable = true) Instant cancelledAt,
      @Nullable @Schema(nullable = true) String mailOutcome) {
    public static Invitation from(final PersonAccessInvitation value, final Instant now) {
      final String state = resolveInvitationState(value, now);
      final var platform = value.getPlatformIssuer();
      final var issuer = value.getInstitutionalIssuer();
      final String issuerKind;
      final UUID issuerId;
      final String issuerName;
      if (platform != null) {
        issuerKind = "PLATFORM";
        issuerId = platform.getId();
        issuerName = platform.getName() + " " + platform.getLastName();
      } else if (issuer != null) {
        issuerKind = "INSTITUTION";
        issuerId = issuer.getId();
        issuerName = issuer.getFirstName() + " " + issuer.getLastName();
      } else {
        final var guardian =
            java.util.Objects.requireNonNull(value.getRepresentation()).getTutorPerson();
        issuerKind = "GUARDIAN";
        issuerId = guardian.getId();
        issuerName = guardian.getFirstName() + " " + guardian.getLastName();
      }
      return new Invitation(
          value.getId(),
          state,
          value.getPurpose().name(),
          issuerKind,
          issuerId,
          issuerName,
          value.getIssuedAt(),
          value.getExpiresAt(),
          value.getConsumedAt(),
          value.getCancelledAt(),
          value.getMailOutcome());
    }

    private static String resolveInvitationState(
        final PersonAccessInvitation value, final Instant now) {
      if (value.getConsumedAt() != null) {
        return "USED";
      }
      if (value.getCancelledAt() != null) {
        return "CANCELLED";
      }
      if (!value.getExpiresAt().isAfter(now)) {
        return "EXPIRED";
      }
      return "PENDING";
    }
  }
}
