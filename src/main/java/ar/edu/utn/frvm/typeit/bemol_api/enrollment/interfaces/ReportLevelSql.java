package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

final class ReportLevelSql {
  private ReportLevelSql() {}

  // Same format as ReportLevelLabel: the version goes before the plan so it is never cut off.
  static final String PLAN =
      """
      concat(CASE WHEN plan.version_number > 1 THEN concat('Versión ', plan.version_number, ' · ') END,
        CASE WHEN strpos(plan.name, path.name) = 0 THEN concat(path.name, ' · ') END, plan.name)
      """;

  static final String LABEL = "concat(level.name, ' · ', " + PLAN + ")";
}
