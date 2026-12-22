package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(requiredProperties = {"id", "firstName", "lastName", "count"})
public record TeacherStudentCountResponse(UUID id, String firstName, String lastName, long count) {}
