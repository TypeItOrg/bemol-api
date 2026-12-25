package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record ManualPrerequisiteOverrideRequest(
    @NotNull @Valid CreateManualCourseEnrollmentRequest enrollment,
    @NotNull @Valid PrerequisiteOverrideRequest decision) {}
