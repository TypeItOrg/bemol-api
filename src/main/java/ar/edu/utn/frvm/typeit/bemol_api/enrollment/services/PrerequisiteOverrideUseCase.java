package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.COURSE_ENROLLMENT_CREATE;
import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE;
import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.COURSE_ENROLLMENT_READ;
import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.ENROLLMENT_APPLICATION_READ;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.CourseNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.ScopedResource;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AcademicAccessGuard;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplicationCourse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.ApplicationNotEditableException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentApplicationNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.EnrollmentApplicationRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicEligibilityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationPrerequisiteOverrideContext;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PrerequisiteOverrideRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PrerequisiteOverrideResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.StudentRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PrerequisiteOverrideUseCase {
  private final AcademicAccessGuard access;
  private final EnrollmentInstitutionLock institutionLock;
  private final AcademicEligibilityService eligibility;
  private final EnrollmentApplicationRepository applications;
  private final CourseRepository courses;
  private final StudentRepository students;
  private final EnrollmentCourseSelectionService selections;
  private final CoursePrerequisiteDecisions decisions;
  private final PrerequisiteOverrideResponses responses;
  private final CourseEnrollmentRepository enrollments;
  private final EnrollmentApplicationPeriodService periods;

  @Transactional
  public PrerequisiteOverrideResponse authorizeSelection(
      final UUID institutionId,
      final UUID applicationId,
      final UUID courseId,
      final PrerequisiteOverrideRequest request) {
    requireApplicationAccess(institutionId, applicationId, courseId);
    institutionLock.lock(institutionId);
    final var application =
        applications
            .findByIdAndInstitutionIdForUpdate(institutionId, applicationId)
            .orElseThrow(EnrollmentApplicationNotFoundException::new);
    final var applicantId = application.getApplicantPerson().getId();
    final var actor = decisions.authorityFor(applicantId);
    final var replay = decisions.replay(institutionId, actor, courseId, applicationId, request);
    if (replay.isPresent()) {
      return responses.from(replay.get());
    }

    final var course = selections.requireCourse(application, courseId);
    final var current = eligibility.evaluate(institutionId, applicantId, course);
    final var approved = decisions.authorize(current, request);
    final var existing = selection(application, courseId);
    if (existing.isEmpty()) {
      AcademicEligibilityService.requireCovered(current, approved);
    }

    final var selection = selectionForAuthorization(application, course, existing);
    final var studentId =
        students
            .findByInstitution_IdAndPerson_Id(institutionId, applicantId)
            .map(student -> student.getId())
            .orElse(null);
    return responses.from(
        decisions.recordSelection(selection, studentId, actor, request, approved));
  }

  private EnrollmentApplicationCourse selectionForAuthorization(
      final EnrollmentApplication application,
      final Course course,
      final Optional<EnrollmentApplicationCourse> existing) {
    if (application.isEditable()) {
      periods.requireOpen(application);
      if (existing.isPresent()) {
        periods.resolveCoursePeriod(application, course, existing.get().getEnrollmentPeriod());
        selections.requireAvailable(application, course.getId());
      }
      final var selection =
          existing.orElseGet(() -> selections.addSelectionForOverride(application, course));
      selection.ensurePendingResolution();
      application.getFormState().advanceRevision();
      return selection;
    }

    if (!application.isPendingEvaluation() && !application.isAdmitted()) {
      throw new ApplicationNotEditableException(application.getId());
    }
    final var selection = existing.orElseThrow(EnrollmentApplicationNotFoundException::new);
    selection.ensurePendingResolution();
    return selection;
  }

  @Transactional(readOnly = true)
  public ApplicationPrerequisiteOverrideContext applicationContext(
      final UUID institutionId, final UUID applicationId, final UUID courseId) {
    requireApplicationAccess(institutionId, applicationId, courseId);

    final var application =
        applications
            .findByIdAndInstitutionId(institutionId, applicationId)
            .orElseThrow(EnrollmentApplicationNotFoundException::new);
    decisions.authorityFor(application.getApplicantPerson().getId());
    final var course = course(institutionId, courseId);
    if (!course
            .getStudyPlanSpace()
            .getStudyPlan()
            .getTrainingPath()
            .getId()
            .equals(application.getTrainingPathId())
        || (application.getAcademicYear() != null
            && !application.getAcademicYear().getId().equals(course.getAcademicYear().getId()))) {
      throw new EnrollmentApplicationNotFoundException();
    }
    final var selectionId =
        selection(application, courseId).map(selected -> selected.getId()).orElse(null);
    final var current =
        eligibility.evaluate(institutionId, application.getApplicantPerson().getId(), course);
    return new ApplicationPrerequisiteOverrideContext(
        selectionId,
        current,
        selectionId == null ? List.of() : selectionDecisions(institutionId, selectionId));
  }

  @Transactional(readOnly = true)
  public AcademicEligibilityResponse manualEligibility(
      final UUID institutionId, final UUID courseId, final UUID studentId) {
    access.require(
        COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE, institutionId, ScopedResource.COURSE, courseId);
    access.require(COURSE_ENROLLMENT_CREATE, institutionId, ScopedResource.COURSE, courseId);
    final var student =
        students
            .findByIdAndInstitution_Id(studentId, institutionId)
            .orElseThrow(
                () -> new EnrollmentValidationException(EnrollmentMessages.PERSON_ID_NOT_FOUND));
    decisions.authorityFor(student.getPerson().getId());
    return eligibility.evaluate(
        institutionId, student.getPerson().getId(), course(institutionId, courseId));
  }

  @Transactional(readOnly = true)
  public List<PrerequisiteOverrideResponse> enrollmentDecisions(
      final UUID institutionId, final UUID enrollmentId) {
    access.require(
        COURSE_ENROLLMENT_READ, institutionId, ScopedResource.COURSE_ENROLLMENT, enrollmentId);
    final var enrollment =
        enrollments
            .findByIdAndInstitutionId(enrollmentId, institutionId)
            .orElseThrow(
                () ->
                    new EnrollmentValidationException(
                        EnrollmentMessages.COURSE_ENROLLMENT_NOT_FOUND));
    final var selection = enrollment.getApplicationCourse();
    if (selection != null) {
      return selectionDecisions(institutionId, selection.getId());
    }
    return responses.from(
        institutionId, decisions.byEnrollment(institutionId, enrollmentId).stream().toList());
  }

  private Course course(final UUID institutionId, final UUID courseId) {
    return courses
        .findByIdAndInstitution_Id(courseId, institutionId)
        .orElseThrow(CourseNotFoundException::new);
  }

  private void requireApplicationAccess(
      final UUID institutionId, final UUID applicationId, final UUID courseId) {
    access.require(
        COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE, institutionId, ScopedResource.COURSE, courseId);
    access.require(
        COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE,
        institutionId,
        ScopedResource.ENROLLMENT_APPLICATION,
        applicationId);
    access.require(
        ENROLLMENT_APPLICATION_READ,
        institutionId,
        ScopedResource.ENROLLMENT_APPLICATION,
        applicationId);
  }

  private List<PrerequisiteOverrideResponse> selectionDecisions(
      final UUID institutionId, final UUID selectionId) {
    return responses.from(
        institutionId,
        decisions
            .bySelection(institutionId, List.of(selectionId))
            .getOrDefault(selectionId, List.of()));
  }

  private Optional<EnrollmentApplicationCourse> selection(
      final EnrollmentApplication application, final UUID courseId) {
    return application.getCourseSelections().stream()
        .filter(selection -> selection.getCourse().getId().equals(courseId))
        .findFirst();
  }
}
