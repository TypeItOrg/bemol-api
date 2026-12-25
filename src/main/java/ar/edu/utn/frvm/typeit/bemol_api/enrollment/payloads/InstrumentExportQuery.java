package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record InstrumentExportQuery(
    @NotNull UUID academicYearId,
    @Nullable UUID trainingPathId,
    @Nullable UUID instrumentId,
    @Size(max = 100) @Nullable String search,
    @Nullable UUID classId,
    @Nullable CourseEnrollmentStatus status,
    @Nullable AcademicEnrollmentStatus academicStatus,
    @NotNull View view) {

  public enum View {
    SUMMARY,
    CLASSES,
    ROSTER
  }
}
