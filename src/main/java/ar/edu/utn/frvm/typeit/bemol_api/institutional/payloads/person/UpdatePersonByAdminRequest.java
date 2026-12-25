package ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.person;

import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.NAME_MAX;
import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.NAME_MIN;
import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.NAME_PATTERN;

import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.RecordedSex;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record UpdatePersonByAdminRequest(
    @Size(min = NAME_MIN, max = NAME_MAX) @Pattern(regexp = NAME_PATTERN)
        @Nullable String firstName,
    @Size(min = NAME_MIN, max = NAME_MAX) @Pattern(regexp = NAME_PATTERN) @Nullable String lastName,
    @Pattern(
            regexp =
                ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints
                    .DOCUMENT_PATTERN)
        @Nullable String documentNumber,
    @ar.edu.utn.frvm.typeit.bemol_api.common.validation.MinimumAge(
            ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.MINIMUM_AGE)
        @Nullable LocalDate birthDate,
    @Size(max = 30) @Nullable String phoneNumber,
    @Nullable UUID nationalityCountryId,
    @Nullable RecordedSex recordedSex) {
  public UpdatePersonByAdminRequest(
      final @Nullable String firstName,
      final @Nullable String lastName,
      final @Nullable String documentNumber,
      final @Nullable LocalDate birthDate,
      final @Nullable String phoneNumber,
      final @Nullable UUID nationalityCountryId) {
    this(firstName, lastName, documentNumber, birthDate, phoneNumber, nationalityCountryId, null);
  }

  public boolean isEmpty() {
    return firstName == null
        && lastName == null
        && documentNumber == null
        && birthDate == null
        && phoneNumber == null
        && nationalityCountryId == null
        && recordedSex == null;
  }
}
