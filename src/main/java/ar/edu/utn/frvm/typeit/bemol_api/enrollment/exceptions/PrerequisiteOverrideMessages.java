package ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions;

public final class PrerequisiteOverrideMessages {
  private PrerequisiteOverrideMessages() {}

  public static final String PREREQUISITE_OVERRIDE_REASON =
      "Ingresá un motivo de hasta 1000 caracteres para la excepción.";
  public static final String PREREQUISITE_OVERRIDE_STALE =
      "Las correlatividades seleccionadas ya no coinciden con los requisitos pendientes.";
  public static final String PREREQUISITE_OVERRIDE_REQUEST_REUSED =
      "El identificador de decisión ya se usó para otra autorización.";
}
