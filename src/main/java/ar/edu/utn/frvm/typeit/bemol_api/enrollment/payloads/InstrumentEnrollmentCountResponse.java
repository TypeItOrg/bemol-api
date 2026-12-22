package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.InstrumentIcon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(
    requiredProperties = {
      "instrumentId",
      "instrumentName",
      "instrumentIcon",
      "enrolledStudents",
      "totalStudents"
    })
public record InstrumentEnrollmentCountResponse(
    UUID instrumentId,
    String instrumentName,
    InstrumentIcon instrumentIcon,
    long enrolledStudents,
    long totalStudents) {}
