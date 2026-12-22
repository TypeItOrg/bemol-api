package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record InstrumentClassEnrollmentRow(
    UUID courseClassId,
    UUID enrollmentId,
    UUID studentId,
    String studentFirstName,
    String studentLastName,
    String documentNumber,
    @Nullable String fileNumber,
    CourseEnrollmentStatus status,
    AcademicEnrollmentStatus academicStatus) {

  public InstrumentAvailabilityStudentResponse toStudentResponse() {
    return new InstrumentAvailabilityStudentResponse(
        enrollmentId,
        studentId,
        studentLastName + ", " + studentFirstName,
        documentNumber,
        fileNumber,
        status,
        academicStatus);
  }
}
