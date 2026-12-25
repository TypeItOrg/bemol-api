package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(requiredProperties = {"id", "name"})
public record StudentHistoryOption(UUID id, String name) {
  public enum Kind {
    PATH,
    PLAN,
    LEVEL,
    YEAR
  }
}
