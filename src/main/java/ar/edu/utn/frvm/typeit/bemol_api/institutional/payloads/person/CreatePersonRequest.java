package ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.person;

import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.DOCUMENT_PATTERN;
import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.MINIMUM_AGE;
import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.NAME_MAX;
import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.NAME_MIN;
import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.NAME_PATTERN;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.SystemRoleCode;
import ar.edu.utn.frvm.typeit.bemol_api.common.validation.MinimumAge;
import ar.edu.utn.frvm.typeit.bemol_api.common.validation.ValidationMessages;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.RecordedSex;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record CreatePersonRequest(
    @NotBlank(message = ValidationMessages.FIRST_NAME_REQUIRED)
        @Size.List({
          @Size(min = NAME_MIN, message = ValidationMessages.FIRST_NAME_MIN_LENGTH),
          @Size(max = NAME_MAX, message = ValidationMessages.FIRST_NAME_MAX_LENGTH)
        })
        @Pattern(regexp = NAME_PATTERN, message = ValidationMessages.FIRST_NAME_FORMAT)
        String firstName,
    @NotBlank(message = ValidationMessages.LAST_NAME_REQUIRED)
        @Size.List({
          @Size(min = NAME_MIN, message = ValidationMessages.LAST_NAME_MIN_LENGTH),
          @Size(max = NAME_MAX, message = ValidationMessages.LAST_NAME_MAX_LENGTH)
        })
        @Pattern(regexp = NAME_PATTERN, message = ValidationMessages.LAST_NAME_FORMAT)
        String lastName,
    @NotBlank(message = ValidationMessages.DOCUMENT_REQUIRED)
        @Pattern(regexp = DOCUMENT_PATTERN, message = ValidationMessages.DOCUMENT_FORMAT)
        String documentNumber,
    @NotBlank(message = ValidationMessages.PERSON_EMAIL_REQUIRED)
        @Email(message = ValidationMessages.PERSON_EMAIL_FORMAT)
        @Size(max = 150, message = ValidationMessages.PERSON_EMAIL_MAX_LENGTH)
        String email,
    @NotBlank(message = ValidationMessages.PHONE_REQUIRED)
        @Size(max = 30, message = ValidationMessages.PHONE_MAX_LENGTH)
        String phoneNumber,
    @NotNull(message = ValidationMessages.BIRTH_DATE_REQUIRED) @MinimumAge(MINIMUM_AGE)
        LocalDate birthDate,
    @Nullable SystemRoleCode initialRole,
    @NotNull(message = ValidationMessages.NATIONALITY_REQUIRED) UUID nationalityCountryId,
    @Nullable RecordedSex recordedSex) {
  public CreatePersonRequest(
      final String firstName,
      final String lastName,
      final String documentNumber,
      final String email,
      final String phoneNumber,
      final LocalDate birthDate,
      final @Nullable SystemRoleCode initialRole,
      final UUID nationalityCountryId) {
    this(
        firstName,
        lastName,
        documentNumber,
        email,
        phoneNumber,
        birthDate,
        initialRole,
        nationalityCountryId,
        null);
  }
}
