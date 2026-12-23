package ar.edu.utn.frvm.typeit.bemol_api.contact.services;

import ar.edu.utn.frvm.typeit.bemol_api.audit.services.MailAuditRecorder;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailAuditContext;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailMessage;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailMessages;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailProperties;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailSender;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailSendingException;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailType;
import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailVisitor;
import ar.edu.utn.frvm.typeit.bemol_api.contact.config.ContactProperties;
import ar.edu.utn.frvm.typeit.bemol_api.contact.exceptions.ContactLimitException;
import ar.edu.utn.frvm.typeit.bemol_api.contact.exceptions.ContactUnavailableException;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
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
  private final MailAuditRecorder audit;
  private final SpringTemplateEngine templates;

  // Synchronous: the visitor is only thanked once the message has left.
  public void execute(final MailVisitor visitor) {
    if (contactProperties.recipient().isBlank()) {
      throw new ContactUnavailableException();
    }

    final ContactDecision decision = limiter.decide(visitor);

    switch (decision) {
      case ALLOWED -> send(visitor);
      // Already received: the visitor is thanked again and nothing else is sent.
      case REPEATED_EMAIL -> recordBlocked(visitor, decision);
      case NETWORK_LIMIT -> {
        recordBlocked(visitor, decision);
        throw new ContactLimitException();
      }
      case NETWORK_FLOOD -> throw new ContactLimitException();
      case GLOBAL_LIMIT -> {
        recordBlocked(visitor, decision);
        throw new ContactUnavailableException();
      }
    }
  }

  private void send(final MailVisitor visitor) {
    try {
      mailSender.send(contactMessage(visitor));
    } catch (final MailSendingException exception) {
      limiter.release(visitor);
      throw exception;
    }
  }

  private void recordBlocked(final MailVisitor visitor, final ContactDecision decision) {
    audit.recordBlocked(
        MailAuditContext.forVisitor(visitor),
        MailType.CONTACT_REQUEST,
        contactProperties.recipient(),
        decision.getReason());
  }

  private MailMessage contactMessage(final MailVisitor visitor) {
    final Context context = new Context(Locale.forLanguageTag("es"));
    context.setVariable("email", visitor.email());

    return new MailMessage(
        mailProperties.from(),
        contactProperties.recipient(),
        MailMessages.CONTACT_REQUEST_SUBJECT,
        templates.process("mail/contact-request", context),
        MailType.CONTACT_REQUEST,
        MailAuditContext.forVisitor(visitor),
        visitor.email());
  }
}
