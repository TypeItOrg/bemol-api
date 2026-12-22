package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TeacherAssignedClassRow(
    UUID teacherId,
    String teacherFirstName,
    String teacherLastName,
    String teacherDocumentNumber,
    UUID courseClassId,
    int classNumber,
    UUID courseId,
    String academicSpaceName,
    UUID trainingPathId,
    String trainingPathName,
    String studyPlanName,
    int studyPlanVersion,
    @Nullable String academicLevelName,
    @Nullable Integer academicLevelOrder,
    @Nullable String instrumentName,
    int academicYear) {

  public String teacherDisplayName() {
    return teacherLastName + ", " + teacherFirstName;
  }

  public String classLabel() {
    return "Clase " + classNumber;
  }
}
