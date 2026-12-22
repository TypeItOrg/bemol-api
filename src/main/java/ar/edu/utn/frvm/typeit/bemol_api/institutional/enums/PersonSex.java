package ar.edu.utn.frvm.typeit.bemol_api.institutional.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PersonSex {
  FEMALE("Femenino"),
  MALE("Masculino"),
  NON_BINARY("No binario"),
  UNSPECIFIED("No especificado");

  private final String label;
}
