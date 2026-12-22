package ar.edu.utn.frvm.typeit.bemol_api.contact.services;

import ar.edu.utn.frvm.typeit.bemol_api.audit.enums.AuditActorKind;
import ar.edu.utn.frvm.typeit.bemol_api.common.logging.RequestLoggingFilter;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailAuditContext;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailMessage;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailMessages;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailProperties;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailSender;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailType;
import ar.edu.utn.frvm.typeit.bemol_api.contact.config.ContactProperties;
import ar.edu.utn.frvm.typeit.bemol_api.contact.exceptions.ContactUnavailableException;
import ar.edu.utn.frvm.typeit.bemol_api.contact.payloads.ContactRequest;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

@Service
@RequiredArgsConstructor
public class SendContactRequestUseCase {
  private final ContactProperties contactProperties;
  private final MailProperties mailProperties;
  private final ContactRateLimiter limiter;
  private final MailSender mailSender;
  private final SpringTemplateEngine templates;

  // Synchronous: the visitor is only thanked once the message has left.
  public void execute(final ContactRequest request) {
    if (contactProperties.recipient().isBlank()) {
      throw new ContactUnavailableException();
    }

    limiter.acquire();

    mailSender.send(contactMessage(request.email()));
  }

  private MailMessage contactMessage(final String visitorEmail) {
    final Context context = new Context(Locale.forLanguageTag("es"));
    context.setVariable("email", visitorEmail);

    return new MailMessage(
        mailProperties.from(),
        contactProperties.recipient(),
        MailMessages.CONTACT_REQUEST_SUBJECT,
        templates.process("mail/contact-request", context),
        MailType.CONTACT_REQUEST,
        anonymousContext(),
        visitorEmail);
  }

  private static MailAuditContext anonymousContext() {
    final String requestId = MDC.get(RequestLoggingFilter.MDC_REQUEST_ID_KEY);

    return new MailAuditContext(null, null, AuditActorKind.ANONYMOUS, null, null, requestId, null);
  }
}
