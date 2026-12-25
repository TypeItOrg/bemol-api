package ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums;

import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequiredCondition;
import java.util.Set;

public final class AcademicEvidence {
  public static final Set<CourseEnrollmentStatus> EFFECTIVE_ENROLLMENTS =
      Set.of(CourseEnrollmentStatus.ENROLLED, CourseEnrollmentStatus.COMPLETED);
  public static final Set<AcademicEnrollmentStatus> PASSING_RESULTS =
      Set.of(AcademicEnrollmentStatus.PASSED, AcademicEnrollmentStatus.PROMOTED);
  public static final Set<AcademicEnrollmentStatus> ACHIEVEMENTS =
      Set.of(
          AcademicEnrollmentStatus.PASSED,
          AcademicEnrollmentStatus.PROMOTED,
          AcademicEnrollmentStatus.REGULARIZED);

  private AcademicEvidence() {}

  public static boolean satisfies(
      final AcademicEnrollmentStatus status, final RequiredCondition condition) {
    return PASSING_RESULTS.contains(status)
        || (condition == RequiredCondition.REGULAR
            && status == AcademicEnrollmentStatus.REGULARIZED);
  }
}
