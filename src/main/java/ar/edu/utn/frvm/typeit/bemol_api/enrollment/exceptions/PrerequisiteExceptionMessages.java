package ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions;

public final class PrerequisiteExceptionMessages {
  public static final String PREREQUISITES_PENDING_PREFIX =
      "No se puede inscribir sin cumplir las siguientes correlatividades: ";
  public static final String EXCEPTION_PERMISSION_DENIED =
      "No tenés permisos para autorizar inscripciones excepcionales por incumplimiento de correlatividades.";
  public static final String EXCEPTION_REASON_REQUIRED =
      "Indicá un motivo obligatorio para autorizar la excepción de correlatividades.";
  public static final String EXCEPTION_REASON_TOO_LONG =
      "El motivo de la excepción no puede superar los 2000 caracteres.";
  public static final String EXCEPTION_NOT_NEEDED =
      "El estudiante ya cumple todas las correlatividades; no corresponde registrar una excepción.";
  public static final String EXCEPTION_AUTHORITY_REQUIRED =
      "No se pudo identificar a la autoridad responsable de la excepción.";
  public static final String EXCEPTION_IMMUTABLE =
      "Las autorizaciones excepcionales de correlatividades son inmutables.";
  public static final String EXCEPTION_CONSISTENCY_INVALID =
      "La autorización excepcional no coincide con la inscripción o sus correlatividades.";

  private PrerequisiteExceptionMessages() {}
}
