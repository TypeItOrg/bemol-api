package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(
    requiredProperties = {
      "academicSpaceName",
      "courseClassLabel",
      "studyPlanName",
      "studyPlanVersion",
      "trainingPathName"
    })
public record ReportSelectedClassResponse(
    String academicSpaceName,
    String courseClassLabel,
    String studyPlanName,
    int studyPlanVersion,
    String trainingPathName) {

  public static ReportSelectedClassResponse from(final CourseClass courseClass) {
    final var course = courseClass.getCourse();
    final var plan = course.getStudyPlan();
    return new ReportSelectedClassResponse(
        course.getAcademicSpace().getName(),
        courseClass.displayName(),
        plan.getName(),
        plan.getVersionNumber(),
        plan.getTrainingPath().getName());
  }
}
