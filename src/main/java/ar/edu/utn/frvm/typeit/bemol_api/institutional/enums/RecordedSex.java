package ar.edu.utn.frvm.typeit.bemol_api.institutional.enums;

import org.jspecify.annotations.Nullable;

public enum RecordedSex {
  MALE,
  FEMALE,
  UNREPORTED;

  public @Nullable RecordedSex recordedValue() {
    return this == UNREPORTED ? null : this;
  }
}
