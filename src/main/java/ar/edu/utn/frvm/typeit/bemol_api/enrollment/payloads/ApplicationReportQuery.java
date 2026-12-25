package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ApplicationReportQuery(
    @NotNull UUID academicYearId,
    @Nullable UUID trainingPathId,
    @Nullable UUID levelId,
    @Nullable EnrollmentApplicationStatus applicationStatus,
    @Nullable Instant asOf) {}
