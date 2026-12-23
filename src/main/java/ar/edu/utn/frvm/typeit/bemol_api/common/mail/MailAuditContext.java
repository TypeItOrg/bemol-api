package ar.edu.utn.frvm.typeit.bemol_api.common.mail;

import ar.edu.utn.frvm.typeit.bemol_api.audit.enums.AuditActorKind;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedPlatformAccount;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.common.logging.RequestLoggingFilter;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;
import org.springframework.security.core.context.SecurityContextHolder;

/** Immutable identifiers captured before the mail executor loses the request context. */
public record MailAuditContext(
    @Nullable UUID institutionId,
    @Nullable UUID personId,
    AuditActorKind actorKind,
    @Nullable UUID actorPersonId,
    @Nullable UUID actorPlatformAccountId,
    @Nullable String requestId,
    @Nullable UUID invitationId,
    @Nullable MailVisitor visitor) {
  public MailAuditContext(
      final UUID institutionId,
      final UUID personId,
      final AuditActorKind actorKind,
      final @Nullable UUID actorPersonId,
      final @Nullable UUID actorPlatformAccountId,
      final @Nullable String requestId) {
    this(
        institutionId,
        personId,
        actorKind,
        actorPersonId,
        actorPlatformAccountId,
        requestId,
        null,
        null);
  }

  public MailAuditContext forInvitation(final UUID id) {
    return new MailAuditContext(
        institutionId,
        personId,
        actorKind,
        actorPersonId,
        actorPlatformAccountId,
        requestId,
        id,
        visitor);
  }

  public static MailAuditContext forVisitor(final MailVisitor visitor) {
    return new MailAuditContext(
        null,
        null,
        AuditActorKind.ANONYMOUS,
        null,
        null,
        MDC.get(RequestLoggingFilter.MDC_REQUEST_ID_KEY),
        null,
        visitor);
  }

  public static MailAuditContext forPlatformAccount(final UUID accountId) {
    return new MailAuditContext(
        null,
        null,
        AuditActorKind.PLATFORM,
        null,
        accountId,
        MDC.get(RequestLoggingFilter.MDC_REQUEST_ID_KEY),
        null,
        null);
  }

  public static MailAuditContext capture(final UUID institutionId, final UUID personId) {
    final var authentication = SecurityContextHolder.getContext().getAuthentication();
    final Object principal = authentication == null ? null : authentication.getPrincipal();
    final String requestId = MDC.get(RequestLoggingFilter.MDC_REQUEST_ID_KEY);
    if (principal instanceof JwtAuthenticatedUser user) {
      return new MailAuditContext(
          institutionId,
          personId,
          AuditActorKind.INSTITUTION,
          user.actorPersonId(),
          null,
          requestId);
    }
    if (principal instanceof JwtAuthenticatedPlatformAccount account) {
      return new MailAuditContext(
          institutionId,
          personId,
          AuditActorKind.PLATFORM,
          null,
          account.platformAccountId(),
          requestId);
    }
    return new MailAuditContext(
        institutionId, personId, AuditActorKind.ANONYMOUS, null, null, requestId);
  }
}
