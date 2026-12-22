package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record DetailedEnrollmentApplicationRow(
    UUID applicationId,
    EnrollmentApplicationStatus status,
    @Nullable Integer academicYear,
    String firstName,
    String lastName,
    String documentNumber,
    @Nullable LocalDate birthDate,
    @Nullable PersonSex sex,
    @Nullable String nationalityName,
    @Nullable Boolean currentlyStudying,
    @Nullable EducationLevel educationLevel,
    @Nullable Boolean secondaryCompleted,
    UUID trainingPathId,
    String trainingPathName,
    @Nullable String preferredShift,
    @Nullable Boolean allowsImageUse) {}
