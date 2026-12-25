package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record DemographicReportQuery(
    @NotNull UUID academicYearId,
    @Nullable UUID trainingPathId,
    @Nullable UUID levelId,
    @Nullable LocalDate startDate,
    @Nullable LocalDate endDate,
    @Nullable Instant asOf,
    @Size(max = 2048) @Nullable String ageRanges) {}
