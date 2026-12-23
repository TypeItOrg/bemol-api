package ar.edu.utn.frvm.typeit.bemol_api.contact.services;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ContactDecision {
  ALLOWED(""),
  REPEATED_EMAIL("El mismo correo ya se había enviado en las últimas 24 horas"),
  NETWORK_LIMIT("Demasiados intentos desde la misma conexión en 24 horas"),
  // The same network kept going: enough of its attempts are already audited.
  NETWORK_FLOOD(""),
  GLOBAL_LIMIT("Se alcanzó el máximo de contactos por hora de todo el sitio");

  private final String reason;
}
