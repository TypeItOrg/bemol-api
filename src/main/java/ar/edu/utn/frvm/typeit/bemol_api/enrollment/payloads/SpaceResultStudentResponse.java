package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(requiredProperties = {"id", "firstName", "lastName", "academicStatus"})
public record SpaceResultStudentResponse(
    UUID id, String firstName, String lastName, AcademicEnrollmentStatus academicStatus) {}
