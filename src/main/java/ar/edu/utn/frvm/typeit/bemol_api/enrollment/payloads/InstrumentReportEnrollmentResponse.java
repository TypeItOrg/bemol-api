package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "id",
      "studentName",
      "academicSpaceName",
      "courseClassLabel",
      "academicLevelName",
      "studyPlanName",
      "studyPlanVersion",
      "trainingPathName",
      "status",
      "academicStatus",
      "schedules"
    })
public record InstrumentReportEnrollmentResponse(
    UUID id,
    String studentName,
    String academicSpaceName,
    String courseClassLabel,
    @Schema(nullable = true) @Nullable String academicLevelName,
    String studyPlanName,
    int studyPlanVersion,
    String trainingPathName,
    CourseEnrollmentStatus status,
    AcademicEnrollmentStatus academicStatus,
    List<InstrumentReportScheduleResponse> schedules) {

  public static InstrumentReportEnrollmentResponse from(
      CourseEnrollment enrollment, List<InstrumentReportScheduleResponse> schedules) {
    final var metadata = CourseEnrollmentCourseMetadata.from(enrollment.getCourse());
    final var person = enrollment.getStudent().getPerson();

    return new InstrumentReportEnrollmentResponse(
        enrollment.getId(),
        person.getLastName() + ", " + person.getFirstName(),
        metadata.academicSpaceName(),
        enrollment.getCourseClass().displayName(),
        metadata.academicLevelName(),
        metadata.studyPlanName(),
        metadata.studyPlanVersion(),
        metadata.trainingPathName(),
        enrollment.getStatus(),
        enrollment.getAcademicStatus(),
        schedules);
  }
}
