package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(
    requiredProperties = {"instrumentId", "instrumentName", "enrolledStudents", "totalStudents"})
public record InstrumentEnrollmentCountResponse(
    UUID instrumentId, String instrumentName, long enrolledStudents, long totalStudents) {}
