package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE;
import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.COURSE_ENROLLMENT_READ;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicEligibilityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationPrerequisiteOverrideContext;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CourseEnrollmentResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.EnrollmentCourseOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ManualPrerequisiteOverrideRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PrerequisiteOverrideRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PrerequisiteOverrideResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CreateCourseEnrollmentUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.ListEnrollmentApplicationCoursesUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.PrerequisiteOverrideUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/institutions/{institutionId}")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class PrerequisiteOverrideController {
  private final PrerequisiteOverrideUseCase overrides;
  private final CreateCourseEnrollmentUseCase enrollments;
  private final ListEnrollmentApplicationCoursesUseCase courses;

  @GetMapping(
      value = "/enrollment-applications/{applicationId}/prerequisite-override-courses",
      version = Version.V1)
  @RequiresPermission(COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE)
  public ResponseEntity<PaginatedResponse<EnrollmentCourseOptionResponse>> draftCourses(
      @PathVariable final UUID institutionId,
      @PathVariable final UUID applicationId,
      @RequestParam(required = false) final String search,
      @PageableDefault(size = 20) final Pageable pageable) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(courses.forDraftOverride(institutionId, applicationId, search, pageable));
  }

  @GetMapping(value = "/course-enrollments/prerequisite-eligibility", version = Version.V1)
  @RequiresPermission(COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE)
  public ResponseEntity<AcademicEligibilityResponse> manualEligibility(
      @PathVariable final UUID institutionId,
      @RequestParam final UUID courseId,
      @RequestParam final UUID studentId) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(overrides.manualEligibility(institutionId, courseId, studentId));
  }

  @PostMapping(value = "/course-enrollments/prerequisite-overrides", version = Version.V1)
  @RequiresPermission(COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE)
  public CourseEnrollmentResponse enrollManually(
      @PathVariable final UUID institutionId,
      @Valid @RequestBody final ManualPrerequisiteOverrideRequest request) {
    return enrollments.manualWithOverride(institutionId, request);
  }

  @GetMapping(
      value = "/course-enrollments/{enrollmentId}/prerequisite-overrides",
      version = Version.V1)
  @RequiresPermission(COURSE_ENROLLMENT_READ)
  public ResponseEntity<List<PrerequisiteOverrideResponse>> enrollmentDecisions(
      @PathVariable final UUID institutionId, @PathVariable final UUID enrollmentId) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(overrides.enrollmentDecisions(institutionId, enrollmentId));
  }

  @GetMapping(
      value = "/enrollment-applications/{applicationId}/courses/{courseId}/prerequisite-overrides",
      version = Version.V1)
  @RequiresPermission(COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE)
  public ResponseEntity<ApplicationPrerequisiteOverrideContext> applicationContext(
      @PathVariable final UUID institutionId,
      @PathVariable final UUID applicationId,
      @PathVariable final UUID courseId) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(overrides.applicationContext(institutionId, applicationId, courseId));
  }

  @PostMapping(
      value = "/enrollment-applications/{applicationId}/courses/{courseId}/prerequisite-overrides",
      version = Version.V1)
  @RequiresPermission(COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE)
  public PrerequisiteOverrideResponse authorizeSelection(
      @PathVariable final UUID institutionId,
      @PathVariable final UUID applicationId,
      @PathVariable final UUID courseId,
      @Valid @RequestBody final PrerequisiteOverrideRequest request) {
    return overrides.authorizeSelection(institutionId, applicationId, courseId, request);
  }
}
