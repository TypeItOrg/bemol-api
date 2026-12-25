package ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions;

public final class DemographicReportMessages {
  public static final String DEMOGRAPHIC_AGE_RANGE_INVALID =
      "Ingresá rangos de edad con límites enteros, desde el menor hasta el mayor.";
  public static final String DEMOGRAPHIC_AGE_RANGE_OVERLAP =
      "Los rangos de edad no pueden superponerse.";
  public static final String DEMOGRAPHIC_DATES_REQUIRED =
      "Completá las fechas del período que aún no están configuradas para el ciclo.";
  public static final String DEMOGRAPHIC_PERIOD_INVALID =
      "El período solicitado no corresponde al ciclo lectivo.";
  public static final String DEMOGRAPHIC_YEAR_PLANNED =
      "El ciclo lectivo todavía está planificado.";

  public static final String APPLICATION_REPORT_CUTOFF_INVALID =
      "La fecha de generación del reporte no es válida.";

  private DemographicReportMessages() {}
}
