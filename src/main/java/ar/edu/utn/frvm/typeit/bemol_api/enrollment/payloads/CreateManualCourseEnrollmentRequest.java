package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record CreateManualCourseEnrollmentRequest(
    @NotNull UUID studentId,
    @NotNull UUID courseId,
    @NotNull UUID courseClassId,
    @NotEmpty @Valid List<@NotNull @Valid CourseScheduleAssignmentRequest> assignments,
    @Nullable Long expectedVersion,
    @Nullable String idempotencyKey,
    @Size(max = 2000) @Nullable String prerequisiteExceptionReason) {

  public CreateManualCourseEnrollmentRequest(
      final UUID studentId,
      final UUID courseId,
      final UUID courseClassId,
      final List<CourseScheduleAssignmentRequest> assignments,
      final @Nullable Long expectedVersion,
      final @Nullable String idempotencyKey) {
    this(studentId, courseId, courseClassId, assignments, expectedVersion, idempotencyKey, null);
  }
}
