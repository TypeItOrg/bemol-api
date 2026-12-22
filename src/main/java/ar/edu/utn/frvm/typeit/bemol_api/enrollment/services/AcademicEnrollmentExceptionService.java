package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.PrerequisiteRepository;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditEventRecorder;
import ar.edu.utn.frvm.typeit.bemol_api.audit.snapshot.AuditSnapshot;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.CurrentPrincipal;
import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.PlatformAccountRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.audit.EnrollmentAuditAction;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.AcademicEnrollmentException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.PrerequisiteExceptionForbiddenException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.PrerequisiteExceptionMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.AcademicEnrollmentExceptionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicRequirementResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.PersonRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AcademicEnrollmentExceptionService {
  private final AcademicEligibilityService eligibility;
  private final ScopedAuthorizationService authorization;
  private final PrerequisiteRepository prerequisites;
  private final AcademicEnrollmentExceptionRepository exceptions;
  private final PersonRepository people;
  private final PlatformAccountRepository platformAccounts;
  private final AuditEventRecorder audit;
  private final Clock clock;

  @Transactional(propagation = Propagation.MANDATORY)
  public @Nullable PendingAuthorization resolveForEnrollment(
      final UUID institutionId,
      final Person studentPerson,
      final Course course,
      final @Nullable String rawReason) {
    final var evaluation = eligibility.evaluate(institutionId, studentPerson.getId(), course);
    final var unmet = evaluation.requirements().stream().filter(req -> !req.satisfied()).toList();

    if (unmet.isEmpty()) {
      if (rawReason != null) {
        throw new EnrollmentValidationException(PrerequisiteExceptionMessages.EXCEPTION_NOT_NEEDED);
      }

      return null;
    }

    if (rawReason == null) {
      throw new EnrollmentValidationException(
          AcademicEligibilityService.formatPendingMessage(unmet));
    }

    requireExceptionPermission(institutionId, course);

    final String trimmedReason = validateReason(rawReason);
    final var authority = resolveAuthority(institutionId);
    final var unmetIds = unmet.stream().map(AcademicRequirementResponse::prerequisiteId).toList();

    return new PendingAuthorization(
        trimmedReason,
        authority.personId(),
        authority.platformAccountId(),
        authority.name(),
        unmetIds,
        unmet);
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public List<AcademicEnrollmentException> persistAll(
      final Institution institution,
      final CourseEnrollment enrollment,
      final PendingAuthorization pending) {
    final Instant authorizedAt = clock.instant();
    final var byId =
        prerequisites.findAllById(pending.prerequisiteIds()).stream()
            .collect(Collectors.toMap(item -> item.getId(), Function.identity()));

    final List<AcademicEnrollmentException> created =
        pending.prerequisiteIds().stream()
            .map(
                prerequisiteId -> {
                  final var prerequisite = byId.get(prerequisiteId);
                  if (prerequisite == null) {
                    throw new EnrollmentValidationException(
                        PrerequisiteExceptionMessages.EXCEPTION_CONSISTENCY_INVALID);
                  }

                  return AcademicEnrollmentException.authorize(
                      institution,
                      enrollment,
                      prerequisite,
                      pending.reason(),
                      pending.authorityPersonId(),
                      pending.authorityPlatformAccountId(),
                      pending.authorityName(),
                      authorizedAt);
                })
            .toList();

    final var saved = exceptions.saveAll(created);
    recordAudit(institution, enrollment, pending, authorizedAt);

    return saved;
  }

  private void requireExceptionPermission(final UUID institutionId, final Course course) {
    if (authorization.isPlatformAdministrator()) {
      return;
    }

    final UUID trainingPathId = course.getStudyPlan().getTrainingPath().getId();
    final boolean sameInstitution =
        CurrentPrincipal.institutionalUser()
            .map(user -> user.institutionId().equals(institutionId))
            .orElse(false);

    final var access =
        authorization.access(PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION);
    if (!sameInstitution || !access.includes(trainingPathId)) {
      throw new PrerequisiteExceptionForbiddenException();
    }
  }

  private static String validateReason(final String rawReason) {
    final String trimmed = rawReason.trim();
    if (trimmed.isEmpty()) {
      throw new EnrollmentValidationException(
          PrerequisiteExceptionMessages.EXCEPTION_REASON_REQUIRED);
    }

    if (trimmed.length() > AcademicEnrollmentException.MAX_REASON_LENGTH) {
      throw new EnrollmentValidationException(
          PrerequisiteExceptionMessages.EXCEPTION_REASON_TOO_LONG);
    }

    return trimmed;
  }

  private AuthorityIdentity resolveAuthority(final UUID institutionId) {
    final var institutional = CurrentPrincipal.institutionalUser();
    if (institutional.isPresent()) {
      final UUID personId = institutional.get().personId();
      final var person =
          people
              .findByIdAndInstitution_Id(personId, institutionId)
              .filter(entry -> !entry.isDeleted())
              .orElseThrow(
                  () ->
                      new EnrollmentValidationException(
                          PrerequisiteExceptionMessages.EXCEPTION_AUTHORITY_REQUIRED));

      return new AuthorityIdentity(
          person.getId(), null, person.getFirstName() + " " + person.getLastName());
    }

    final var platform = CurrentPrincipal.platformAccount();
    if (platform.isPresent()) {
      final UUID accountId = platform.get().platformAccountId();
      final var account =
          platformAccounts
              .findById(accountId)
              .orElseThrow(
                  () ->
                      new EnrollmentValidationException(
                          PrerequisiteExceptionMessages.EXCEPTION_AUTHORITY_REQUIRED));

      return new AuthorityIdentity(
          null, account.getId(), account.getName() + " " + account.getLastName());
    }

    throw new EnrollmentValidationException(
        PrerequisiteExceptionMessages.EXCEPTION_AUTHORITY_REQUIRED);
  }

  private void recordAudit(
      final Institution institution,
      final CourseEnrollment enrollment,
      final PendingAuthorization pending,
      final Instant authorizedAt) {
    final var spaceName = enrollment.getCourse().getStudyPlanSpace().getAcademicSpace().getName();
    final var unmetLabels =
        pending.unmetRequirements().stream()
            .map(AcademicEligibilityService::formatRequirementLabel)
            .toList();
    final var after =
        AuditSnapshot.fields()
            .expose(
                "courseId", "Identificador del curso", enrollment.getCourse().getId().toString())
            .expose("academicSpaceName", "Espacio curricular", spaceName)
            .expose("reason", "Motivo de la excepción", pending.reason())
            .expose("authorityName", "Responsable", pending.authorityName())
            .expose("authorizedAt", "Fecha de autorización", authorizedAt.toString())
            .expose(
                "unmetPrerequisites",
                "Correlatividades incumplidas",
                String.join("; ", unmetLabels),
                Map.of("items", unmetLabels))
            .build();

    audit.recordSnapshotChange(
        institution,
        enrollment.getStudent().getPerson().getId(),
        EnrollmentAuditAction.COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION_AUTHORIZED,
        CourseEnrollment.AUDIT_TYPE,
        enrollment.getId(),
        "Excepción de correlatividades",
        AuditSnapshot.empty(),
        after);
  }

  public record PendingAuthorization(
      String reason,
      @Nullable UUID authorityPersonId,
      @Nullable UUID authorityPlatformAccountId,
      String authorityName,
      List<UUID> prerequisiteIds,
      List<AcademicRequirementResponse> unmetRequirements) {}

  private record AuthorityIdentity(
      @Nullable UUID personId, @Nullable UUID platformAccountId, String name) {}
}
