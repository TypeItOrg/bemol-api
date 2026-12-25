package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static java.util.Objects.requireNonNull;

import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.ScopedResource;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AcademicAccessGuard;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CoursePrerequisiteDecision;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplicationCourse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentApplicationNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.EnrollmentApplicationRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicEligibilityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.EnrollmentCourseOptionResponse;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ListEnrollmentApplicationCoursesUseCase {

  private final EnrollmentApplicationRepository applicationRepository;
  private final CourseRepository courseRepository;
  private final java.time.Clock clock;
  private final AcademicEligibilityService eligibilityService;
  private final CourseCapacityService capacityService;
  private final CoursePrerequisiteDecisions decisions;
  private final AcademicAccessGuard access;
  private final EnrollmentApplicationPeriodService periods;

  @Transactional(readOnly = true)
  public Page<EnrollmentCourseOptionResponse> execute(
      final UUID institutionId,
      final UUID personId,
      final UUID applicationId,
      final @Nullable String search,
      final @Nullable UUID studyPlanSpaceId,
      final @Nullable Integer academicYear,
      final Pageable pageable) {
    final var application =
        applicationRepository
            .findAccessibleByIdAndInstitutionId(institutionId, personId, applicationId)
            .orElseThrow(EnrollmentApplicationNotFoundException::new);
    return list(application, search, studyPlanSpaceId, academicYear, pageable);
  }

  @Transactional(readOnly = true)
  public PaginatedResponse<EnrollmentCourseOptionResponse> forDraftOverride(
      final UUID institutionId,
      final UUID applicationId,
      final @Nullable String search,
      final Pageable pageable) {
    access.require(
        PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE,
        institutionId,
        ScopedResource.ENROLLMENT_APPLICATION,
        applicationId);
    access.require(
        PermissionCode.ENROLLMENT_APPLICATION_READ,
        institutionId,
        ScopedResource.ENROLLMENT_APPLICATION,
        applicationId);
    final var application =
        applicationRepository
            .findByIdAndInstitutionId(institutionId, applicationId)
            .orElseThrow(EnrollmentApplicationNotFoundException::new);
    decisions.authorityFor(application.getApplicantPerson().getId());
    if (!application.isEditable() || !periods.isOpen(application)) {
      return PaginatedResponse.from(Page.empty(pageable));
    }
    return PaginatedResponse.from(list(application, search, null, null, pageable));
  }

  private Page<EnrollmentCourseOptionResponse> list(
      final EnrollmentApplication application,
      final @Nullable String search,
      final @Nullable UUID studyPlanSpaceId,
      final @Nullable Integer academicYear,
      final Pageable pageable) {
    final var institutionId = application.getInstitution().getId();
    if (application.getTrainingPath() == null) {
      return Page.empty(pageable);
    }

    final var courses =
        courseRepository.findOpenForEnrollment(
            application.getInstitution().getId(),
            application.getTrainingPath().getId(),
            application.getId(),
            application.getApplicantPerson().getId(),
            application.getEnrollmentPeriod() == null
                ? null
                : application.getEnrollmentPeriod().getId(),
            clock.instant(),
            studyPlanSpaceId,
            application.getAcademicYear() == null
                ? academicYear
                : application.getAcademicYear().getYear(),
            search == null || search.isBlank() ? null : search.trim(),
            pageable);
    final var coursesWithCapacity =
        capacityService.findCoursesWithCapacity(
            application.getInstitution().getId(), courses.getContent());

    final var eligibility =
        eligibilityService.evaluateCourses(
            application.getInstitution().getId(),
            application.getApplicantPerson().getId(),
            courses.getContent());

    final var selectionByCourse =
        application.getCourseSelections().stream()
            .collect(
                Collectors.toMap(
                    selection -> selection.getCourse().getId(),
                    EnrollmentApplicationCourse::getId));
    final var approved = decisions.bySelection(institutionId, selectionByCourse.values());

    return courses.map(
        course -> {
          final var current = requireNonNull(eligibility.get(course.getId()));
          final var selectionId = selectionByCourse.get(course.getId());
          final var recorded =
              selectionId == null
                  ? List.<CoursePrerequisiteDecision>of()
                  : approved.getOrDefault(selectionId, List.of());
          final var covered =
              recorded.stream().flatMap(decision -> decision.getRequirements().stream()).toList();
          final var effective =
              new AcademicEligibilityResponse(
                  AcademicEligibilityService.isCovered(current, covered), current.requirements());
          return EnrollmentCourseOptionResponse.from(
              course, coursesWithCapacity.contains(course.getId()), effective);
        });
  }
}
