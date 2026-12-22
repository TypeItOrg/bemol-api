package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.ScopedResource;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AcademicAccessGuard;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicEligibilityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.StudentRepository;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetCourseEnrollmentEligibilityUseCase {
  private static final Set<PermissionCode> ELIGIBILITY_PERMISSIONS =
      Set.of(
          PermissionCode.COURSE_ENROLLMENT_READ,
          PermissionCode.COURSE_ENROLLMENT_CREATE,
          PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION,
          PermissionCode.ENROLLMENT_APPLICATION_COURSE_ENROLL);

  private final AcademicAccessGuard access;
  private final StudentRepository students;
  private final CourseRepository courses;
  private final AcademicEligibilityService eligibility;

  @Transactional(readOnly = true)
  public AcademicEligibilityResponse execute(
      final UUID institutionId, final UUID studentId, final UUID courseId) {
    access.requireAny(ELIGIBILITY_PERMISSIONS, institutionId, ScopedResource.COURSE, courseId);

    final var student =
        students
            .findByIdAndInstitution_Id(studentId, institutionId)
            .orElseThrow(
                () -> new EnrollmentValidationException(EnrollmentMessages.PERSON_ID_NOT_FOUND));
    final var course =
        courses
            .findByIdAndInstitution_Id(courseId, institutionId)
            .filter(entry -> entry.getDeletedAt() == null)
            .orElseThrow(
                () -> new EnrollmentValidationException(EnrollmentMessages.COURSE_NOT_ACTIVE));

    return eligibility.evaluate(institutionId, student.getPerson().getId(), course);
  }
}
