package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record StudentHistoryQuery(
    @NotNull UUID studentId,
    @Nullable UUID trainingPathId,
    @Nullable UUID studyPlanId,
    @Nullable UUID levelId,
    @Nullable UUID academicYearId,
    @Nullable AcademicEnrollmentStatus academicStatus) {}
