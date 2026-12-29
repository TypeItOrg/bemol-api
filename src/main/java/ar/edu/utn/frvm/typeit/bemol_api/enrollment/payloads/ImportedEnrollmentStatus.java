package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import static ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus.NOT_APPLICABLE;
import static ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus.COMPLETED;
import static ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus.ENROLLED;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

public enum ImportedEnrollmentStatus {
  IN_PROGRESS("En curso", ENROLLED, AcademicEnrollmentStatus.IN_PROGRESS),
  PENDING_RESULT("Pendiente de resultado", COMPLETED, AcademicEnrollmentStatus.PENDING_RESULT),
  REGULARIZED("Regularizada", COMPLETED, AcademicEnrollmentStatus.REGULARIZED),
  PROMOTED("Promocionada", COMPLETED, AcademicEnrollmentStatus.PROMOTED),
  PASSED("Aprobada", COMPLETED, AcademicEnrollmentStatus.PASSED),
  FAILED("Desaprobada", COMPLETED, AcademicEnrollmentStatus.FAILED),
  WITHDRAWN("Baja voluntaria", CourseEnrollmentStatus.WITHDRAWN, NOT_APPLICABLE),
  ADMINISTRATIVELY_WITHDRAWN(
      "Baja administrativa", CourseEnrollmentStatus.ADMINISTRATIVELY_WITHDRAWN, NOT_APPLICABLE);

  private final String label;
  private final CourseEnrollmentStatus status;
  private final AcademicEnrollmentStatus result;

  ImportedEnrollmentStatus(
      String label, CourseEnrollmentStatus status, AcademicEnrollmentStatus result) {
    this.label = label;
    this.status = status;
    this.result = result;
  }

  public String label() {
    return label;
  }

  public boolean isHistorical() {
    return status != ENROLLED;
  }

  public boolean matches(CourseEnrollment enrollment) {
    return enrollment.getStatus() == status && enrollment.getAcademicStatus() == result;
  }

  public static Optional<ImportedEnrollmentStatus> fromLabel(String label) {
    if (label.isBlank()) {
      return Optional.of(IN_PROGRESS);
    }
    return Arrays.stream(values()).filter(value -> value.label.equals(label)).findFirst();
  }

  public void apply(CourseEnrollment enrollment, Instant now, UUID actor) {
    switch (this) {
      case IN_PROGRESS -> {}
      case PENDING_RESULT -> enrollment.complete(now);
      case WITHDRAWN, ADMINISTRATIVELY_WITHDRAWN ->
          enrollment.withdraw(status, now, actor, "Importación histórica");
      default -> enrollment.recordAcademicResult(result, now, null);
    }
  }
}
