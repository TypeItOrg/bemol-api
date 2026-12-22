package ar.edu.utn.frvm.typeit.bemol_api.common.mail;

public final class MailMessages {

  public static final String PASSWORD_RECOVERY_SUBJECT = "Recuperación de contraseña";
  public static final String EMAIL_VERIFICATION_SUBJECT = "Confirmá tu correo electrónico";
  public static final String PERSON_ACCESS_INVITATION_SUBJECT = "Activá tu acceso a Bemol";
  public static final String CONTACT_REQUEST_SUBJECT = "Nuevo contacto desde la web de Bemol";
  public static final String SEND_FAILED = "No se pudo enviar el correo.";

  public static final String ACCOUNT_EMAIL_CHANGE_SUBJECT = "Confirmá tu nuevo correo";
  public static final String ACCOUNT_EMAIL_CHANGED_SUBJECT = "Se modificó el correo de tu cuenta";
  public static final String ACCOUNT_EMAIL_CHANGE_REQUESTED_SUBJECT =
      "Se solicitó cambiar tu correo";
  public static final String PASSWORD_CHANGED_SUBJECT = "Se modificó tu contraseña";
  public static final String PASSKEY_REGISTERED_SUBJECT = "Se registró una nueva llave de acceso";

  private MailMessages() {}
}
