package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicLevel;

final class ReportLevelLabel {
  private ReportLevelLabel() {}

  // Same format as ReportLevelSql.
  static String of(final AcademicLevel level) {
    final var plan = level.getStudyPlan();
    final var path = plan.getTrainingPath().getName();
    return level.getName()
        + (plan.getVersionNumber() > 1 ? " · Versión " + plan.getVersionNumber() : "")
        + (plan.getName().contains(path) ? " · " : " · " + path + " · ")
        + plan.getName();
  }
}
