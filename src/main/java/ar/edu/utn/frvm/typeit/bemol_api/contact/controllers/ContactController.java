package ar.edu.utn.frvm.typeit.bemol_api.contact.controllers;

import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailVisitor;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.contact.payloads.ContactRequest;
import ar.edu.utn.frvm.typeit.bemol_api.contact.services.SendContactRequestUseCase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/contact")
@RequiredArgsConstructor
public class ContactController {
  private final SendContactRequestUseCase sendContactRequestUseCase;

  @PostMapping(version = Version.V1)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void send(
      @Valid @RequestBody final ContactRequest request, final HttpServletRequest httpRequest) {
    final MailVisitor visitor =
        new MailVisitor(
            request.email(), httpRequest.getRemoteAddr(), httpRequest.getHeader("User-Agent"));

    sendContactRequestUseCase.execute(visitor);
  }
}
