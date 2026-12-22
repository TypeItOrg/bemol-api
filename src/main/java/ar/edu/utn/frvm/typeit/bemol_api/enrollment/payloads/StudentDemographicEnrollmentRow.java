package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record StudentDemographicEnrollmentRow(
    UUID studentId,
    UUID personId,
    @Nullable LocalDate birthDate,
    @Nullable PersonSex sex,
    @Nullable String nationalityName,
    @Nullable UUID academicLevelId,
    @Nullable String academicLevelName,
    @Nullable Integer academicLevelOrder,
    @Nullable Boolean appCurrentlyStudying,
    @Nullable EducationLevel appEducationLevel,
    @Nullable Boolean appSecondaryCompleted) {}
