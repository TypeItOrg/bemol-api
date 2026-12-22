package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record InstrumentCourseClassRow(
    UUID instrumentId,
    String instrumentName,
    UUID courseClassId,
    int classNumber,
    UUID courseId,
    String academicSpaceName,
    AcademicSpaceFormat format,
    UUID trainingPathId,
    String trainingPathName,
    String studyPlanName,
    int studyPlanVersion,
    @Nullable String academicLevelName,
    @Nullable Integer academicLevelOrder) {

  public String classLabel() {
    return "Clase " + classNumber;
  }
}
