package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TeacherReportQuery(
    @NotNull UUID academicYearId,
    @Nullable UUID trainingPathId,
    @Nullable UUID teacherId,
    @Nullable UUID classId,
    @Nullable CourseEnrollmentStatus status,
    @Nullable AcademicEnrollmentStatus academicStatus,
    @Size(max = 100) @Nullable String search,
    @Nullable View view) {
  public enum View {
    SUMMARY,
    CLASSES,
    ROSTER
  }
}
