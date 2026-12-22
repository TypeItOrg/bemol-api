package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ActiveSlotAssignmentRow(
    UUID scheduleId,
    UUID dayId,
    @Nullable UUID individualSlotId,
    String studentFirstName,
    String studentLastName) {

  public String studentDisplayName() {
    return studentLastName + ", " + studentFirstName;
  }
}
