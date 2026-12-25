package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.security.handlers.SecurityErrorMessages.DEFAULT_FORBIDDEN_MESSAGE;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditEventRecorder;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.audit.EnrollmentAuditAction;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CoursePrerequisiteDecision;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplicationCourse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.PrerequisiteOverrideMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CoursePrerequisiteDecisionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicEligibilityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicRequirementResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ManualPrerequisiteOverrideRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PrerequisiteOverrideRequest;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.services.OperatingContextResolver;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CoursePrerequisiteDecisions {
  private final AcademicEligibilityService eligibility;
  private final CoursePrerequisiteDecisionRepository decisions;
  private final OperatingContextResolver operatingContext;
  private final AuditEventRecorder audit;
  private final Clock clock;

  public UUID authorityFor(final UUID applicantId) {
    final var actor =
        operatingContext
            .currentActorPersonId()
            .orElseThrow(() -> new AccessDeniedException(DEFAULT_FORBIDDEN_MESSAGE));
    if (actor.equals(applicantId)) {
      throw new AccessDeniedException(DEFAULT_FORBIDDEN_MESSAGE);
    }
    return actor;
  }

  public Optional<CoursePrerequisiteDecision> replay(
      final UUID institutionId,
      final UUID actor,
      final UUID courseId,
      final @Nullable UUID applicationId,
      final PrerequisiteOverrideRequest request) {
    final var entry = decisions.findByInstitutionIdAndRequestId(institutionId, request.requestId());
    entry.ifPresent(
        saved -> {
          if (!actor.equals(saved.getAuthorityPersonId())
              || !courseId.equals(saved.getCourseId())
              || !java.util.Objects.equals(applicationId, saved.getApplicationId())
              || !request.reason().strip().equals(saved.getReason())
              || !request
                  .prerequisiteIds()
                  .equals(
                      saved.getRequirements().stream()
                          .map(AcademicRequirementResponse::prerequisiteId)
                          .collect(Collectors.toSet()))) {
            throw conflict();
          }
        });
    return entry;
  }

  public List<AcademicRequirementResponse> authorize(
      final AcademicEligibilityResponse evaluated, final PrerequisiteOverrideRequest request) {
    if (request.reason() == null
        || request.reason().isBlank()
        || request.reason().length() > 1000) {
      throw new EnrollmentValidationException(
          PrerequisiteOverrideMessages.PREREQUISITE_OVERRIDE_REASON);
    }
    final var selected =
        evaluated.requirements().stream()
            .filter(
                requirement ->
                    !requirement.satisfied()
                        && request.prerequisiteIds().contains(requirement.prerequisiteId()))
            .toList();
    if (selected.isEmpty() || selected.size() != request.prerequisiteIds().size()) {
      throw new EnrollmentValidationException(
          PrerequisiteOverrideMessages.PREREQUISITE_OVERRIDE_STALE);
    }
    return selected;
  }

  public void requireEligible(
      final UUID institutionId,
      final UUID personId,
      final Course course,
      final @Nullable EnrollmentApplicationCourse selection) {
    if (selection == null || selection.getId() == null) {
      eligibility.requireEligible(institutionId, personId, course);
      return;
    }
    final var current = eligibility.evaluate(institutionId, personId, course);
    final var approved = bySelection(institutionId, List.of(selection.getId()));
    AcademicEligibilityService.requireCovered(
        current,
        approved.getOrDefault(selection.getId(), List.of()).stream()
            .flatMap(decision -> decision.getRequirements().stream())
            .toList());
  }

  public Map<UUID, List<CoursePrerequisiteDecision>> bySelection(
      final UUID institutionId, final Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return decisions
        .findByInstitutionIdAndSelectionIdInOrderByAuthorizedAtAscIdAsc(institutionId, ids)
        .stream()
        .collect(
            Collectors.groupingBy(
                decision -> java.util.Objects.requireNonNull(decision.getSelectionId())));
  }

  public Optional<CoursePrerequisiteDecision> byEnrollment(
      final UUID institutionId, final UUID enrollmentId) {
    return decisions.findByInstitutionIdAndEnrollmentId(institutionId, enrollmentId);
  }

  public CoursePrerequisiteDecision recordManual(
      final CourseEnrollment enrollment,
      final UUID actor,
      final ManualPrerequisiteOverrideRequest request,
      final List<AcademicRequirementResponse> requirements) {
    final var builder =
        decision(
            enrollment.getInstitution(),
            enrollment.getCourse(),
            enrollment.getStudent().getPerson().getId(),
            actor,
            request.decision(),
            requirements);
    final var saved =
        decisions.save(
            builder
                .studentId(enrollment.getStudent().getId())
                .enrollmentId(enrollment.getId())
                .manualRequest(request.enrollment())
                .build());
    audit.record(
        enrollment.getInstitution(),
        actor,
        saved.getPersonId(),
        EnrollmentAuditAction.COURSE_PREREQUISITE_OVERRIDE,
        CourseEnrollment.AUDIT_TYPE,
        enrollment.getId(),
        auditDetails(saved));
    return saved;
  }

  public CoursePrerequisiteDecision recordSelection(
      final EnrollmentApplicationCourse selection,
      final @Nullable UUID studentId,
      final UUID actor,
      final PrerequisiteOverrideRequest request,
      final List<AcademicRequirementResponse> requirements) {
    final var application = selection.getEnrollmentApplication();
    final var builder =
        decision(
            application.getInstitution(),
            selection.getCourse(),
            application.getApplicantPerson().getId(),
            actor,
            request,
            requirements);
    final var saved =
        decisions.save(
            builder
                .studentId(studentId)
                .applicationId(application.getId())
                .selectionId(selection.getId())
                .build());
    audit.record(
        application.getInstitution(),
        actor,
        saved.getPersonId(),
        EnrollmentAuditAction.COURSE_PREREQUISITE_OVERRIDE,
        EnrollmentApplication.AUDIT_TYPE,
        application.getId(),
        auditDetails(saved));
    return saved;
  }

  private CoursePrerequisiteDecision.CoursePrerequisiteDecisionBuilder decision(
      final Institution institution,
      final Course course,
      final UUID applicantId,
      final UUID actor,
      final PrerequisiteOverrideRequest request,
      final List<AcademicRequirementResponse> requirements) {
    return CoursePrerequisiteDecision.builder()
        .id(UUID.randomUUID())
        .institutionId(institution.getId())
        .requestId(request.requestId())
        .personId(applicantId)
        .courseId(course.getId())
        .studyPlanSpaceId(course.getStudyPlanSpace().getId())
        .requirements(requirements)
        .reason(request.reason().strip())
        .authorityPersonId(actor)
        .authorizedAt(clock.instant());
  }

  private Map<String, Object> auditDetails(final CoursePrerequisiteDecision decision) {
    return Map.of(
        "decisionId",
        decision.getId(),
        "courseId",
        decision.getCourseId(),
        "studyPlanSpaceId",
        decision.getStudyPlanSpaceId(),
        "reason",
        decision.getReason(),
        "requirements",
        decision.getRequirements());
  }

  public static EnrollmentValidationException conflict() {
    return new EnrollmentValidationException(
        PrerequisiteOverrideMessages.PREREQUISITE_OVERRIDE_REQUEST_REUSED);
  }
}
