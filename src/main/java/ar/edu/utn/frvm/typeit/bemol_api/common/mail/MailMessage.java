package ar.edu.utn.frvm.typeit.bemol_api.common.mail;

import org.jspecify.annotations.Nullable;

public record MailMessage(
    String from,
    String to,
    String subject,
    String htmlBody,
    MailType type,
    MailAuditContext auditContext,
    @Nullable String replyTo) {
  public MailMessage(
      final String from,
      final String to,
      final String subject,
      final String htmlBody,
      final MailType type,
      final MailAuditContext auditContext) {
    this(from, to, subject, htmlBody, type, auditContext, null);
  }
}
