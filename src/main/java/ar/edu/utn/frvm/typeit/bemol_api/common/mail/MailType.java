package ar.edu.utn.frvm.typeit.bemol_api.common.mail;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MailType {
  ACCOUNT_EMAIL_CHANGE("Cambio de correo de acceso"),
  CONTACT_REQUEST("Contacto desde la landing"),
  EMAIL_VERIFICATION("Verificación de correo"),
  PASSWORD_CHANGE("Cambio de contraseña"),
  PASSWORD_RECOVERY("Recuperación de contraseña"),
  PERSON_ACCESS_INVITATION("Invitación de acceso propio"),
  PASSKEY_REGISTERED("Registro de llave de acceso");

  private final String label;
}
