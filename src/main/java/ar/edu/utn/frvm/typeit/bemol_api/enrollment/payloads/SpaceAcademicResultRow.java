package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record SpaceAcademicResultRow(
    UUID studyPlanSpaceId,
    String academicSpaceName,
    int spaceDisplayOrder,
    UUID trainingPathId,
    String trainingPathName,
    UUID studyPlanId,
    String studyPlanName,
    int studyPlanVersion,
    @Nullable UUID academicLevelId,
    @Nullable String academicLevelName,
    @Nullable Integer academicLevelOrder,
    UUID studentId,
    String studentFirstName,
    String studentLastName,
    String documentNumber,
    @Nullable String fileNumber,
    AcademicEnrollmentStatus academicStatus,
    int academicYear,
    @Nullable Instant completedAt,
    Instant enrolledAt) {

  public SpaceAcademicResultStudentResponse toStudentResponse() {
    return new SpaceAcademicResultStudentResponse(
        studentId,
        studentFirstName + " " + studentLastName,
        documentNumber,
        fileNumber,
        academicStatus,
        academicYear,
        completedAt);
  }
}
