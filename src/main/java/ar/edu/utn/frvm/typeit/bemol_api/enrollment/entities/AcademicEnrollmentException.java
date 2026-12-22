package ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Prerequisite;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequiredCondition;
import ar.edu.utn.frvm.typeit.bemol_api.common.persistence.GeneratedUUIDv7;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.PrerequisiteExceptionMessages;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "academic_enrollment_exceptions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder(access = AccessLevel.PRIVATE)
public class AcademicEnrollmentException {
  public static final int MAX_REASON_LENGTH = 2000;
  public static final int MAX_AUTHORITY_NAME_LENGTH = 300;

  @Id
  @GeneratedUUIDv7
  @Column(name = "exception_id")
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "institution_id", nullable = false)
  private Institution institution;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "course_enrollment_id", nullable = false)
  private CourseEnrollment courseEnrollment;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "person_id", nullable = false)
  private Person person;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "course_id", nullable = false)
  private Course course;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "prerequisite_id", nullable = false)
  private Prerequisite prerequisite;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "required_study_plan_space_id", nullable = false)
  private StudyPlanSpace requiredStudyPlanSpace;

  @Enumerated(EnumType.STRING)
  @Column(name = "required_condition", nullable = false, length = 20)
  private RequiredCondition requiredCondition;

  @Column(name = "reason", nullable = false, length = MAX_REASON_LENGTH)
  private String reason;

  @Column(name = "authority_person_id")
  private @Nullable UUID authorityPersonId;

  @Column(name = "authority_platform_account_id")
  private @Nullable UUID authorityPlatformAccountId;

  @Column(name = "authority_name", nullable = false, length = MAX_AUTHORITY_NAME_LENGTH)
  private String authorityName;

  @Column(name = "authorized_at", nullable = false)
  private Instant authorizedAt;

  public static AcademicEnrollmentException authorize(
      final Institution institution,
      final CourseEnrollment enrollment,
      final Prerequisite prerequisite,
      final String reason,
      final @Nullable UUID authorityPersonId,
      final @Nullable UUID authorityPlatformAccountId,
      final String authorityName,
      final Instant authorizedAt) {
    final String normalizedReason = normalizeReason(reason);
    validateAuthority(authorityPersonId, authorityPlatformAccountId, authorityName);

    return AcademicEnrollmentException.builder()
        .institution(institution)
        .courseEnrollment(enrollment)
        .person(enrollment.getStudent().getPerson())
        .course(enrollment.getCourse())
        .prerequisite(prerequisite)
        .requiredStudyPlanSpace(prerequisite.getRequiredStudyPlanSpace())
        .requiredCondition(prerequisite.getRequiredCondition())
        .reason(normalizedReason)
        .authorityPersonId(authorityPersonId)
        .authorityPlatformAccountId(authorityPlatformAccountId)
        .authorityName(truncateAuthorityName(authorityName.trim()))
        .authorizedAt(authorizedAt)
        .build();
  }

  private static String normalizeReason(final String reason) {
    final String trimmed = reason.trim();
    if (trimmed.isEmpty()) {
      throw new EnrollmentValidationException(
          PrerequisiteExceptionMessages.EXCEPTION_REASON_REQUIRED);
    }

    if (trimmed.length() > MAX_REASON_LENGTH) {
      throw new EnrollmentValidationException(
          PrerequisiteExceptionMessages.EXCEPTION_REASON_TOO_LONG);
    }

    return trimmed;
  }

  private static void validateAuthority(
      final @Nullable UUID authorityPersonId,
      final @Nullable UUID authorityPlatformAccountId,
      final String authorityName) {
    final boolean hasExactlyOneAuthority =
        (authorityPersonId == null) != (authorityPlatformAccountId == null);
    if (!hasExactlyOneAuthority || authorityName.trim().isEmpty()) {
      throw new EnrollmentValidationException(
          PrerequisiteExceptionMessages.EXCEPTION_AUTHORITY_REQUIRED);
    }
  }

  private static String truncateAuthorityName(final String value) {
    if (value.length() <= MAX_AUTHORITY_NAME_LENGTH) {
      return value;
    }

    return value.substring(0, MAX_AUTHORITY_NAME_LENGTH);
  }
}
