package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationCourseStatus;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record DetailedEnrollmentCourseRow(
    UUID applicationId,
    UUID courseId,
    String academicSpaceName,
    @Nullable UUID academicLevelId,
    @Nullable String academicLevelName,
    @Nullable Integer academicLevelOrder,
    @Nullable String instrumentName,
    EnrollmentApplicationCourseStatus courseStatus) {}
