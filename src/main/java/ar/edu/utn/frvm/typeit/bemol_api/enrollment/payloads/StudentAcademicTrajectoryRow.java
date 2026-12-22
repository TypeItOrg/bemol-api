package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record StudentAcademicTrajectoryRow(
    UUID studyPlanId,
    String studyPlanName,
    int studyPlanVersion,
    UUID trainingPathId,
    String trainingPathName,
    UUID studyPlanSpaceId,
    String academicSpaceName,
    @Nullable String academicLevelName,
    @Nullable Integer academicLevelOrder,
    int spaceDisplayOrder,
    @Nullable UUID instrumentId,
    @Nullable String instrumentName,
    AcademicEnrollmentStatus academicStatus,
    int academicYear,
    @Nullable Instant completedAt,
    Instant enrolledAt) {

  public StudentAcademicTrajectoryItemResponse toItemResponse() {
    return new StudentAcademicTrajectoryItemResponse(
        studyPlanId,
        studyPlanName,
        studyPlanVersion,
        trainingPathId,
        trainingPathName,
        studyPlanSpaceId,
        academicSpaceName,
        academicLevelName,
        instrumentName,
        academicStatus,
        academicYear,
        completedAt);
  }
}
