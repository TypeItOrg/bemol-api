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
      "totalStudents",
      "hasOffer"
    })
public record InstrumentEnrollmentCountResponse(
    UUID instrumentId,
    String instrumentName,
    InstrumentIcon instrumentIcon,
    long enrolledStudents,
    long totalStudents,
    boolean hasOffer) {
  public InstrumentEnrollmentCountResponse withoutOffer() {
    return new InstrumentEnrollmentCountResponse(
        instrumentId, instrumentName, instrumentIcon, 0, 0, false);
  }
}
