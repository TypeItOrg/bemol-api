package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Prerequisite;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequiredCondition;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.PrerequisiteRepository;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditEventRecorder;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.PlatformAccountRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.AccessScope;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.audit.EnrollmentAuditAction;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.AcademicEnrollmentException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.PrerequisiteExceptionForbiddenException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.PrerequisiteExceptionMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.AcademicEnrollmentExceptionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicEligibilityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicRequirementResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.PersonRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AcademicEnrollmentExceptionServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-22T18:00:00Z");

  private AcademicEligibilityService eligibility;
  private ScopedAuthorizationService authorization;
  private PrerequisiteRepository prerequisites;
  private AcademicEnrollmentExceptionRepository exceptions;
  private PersonRepository people;
  private PlatformAccountRepository platformAccounts;
  private AuditEventRecorder audit;
  private AcademicEnrollmentExceptionService service;

  private UUID institutionId;
  private UUID trainingPathId;
  private UUID studentPersonId;
  private UUID authorityPersonId;
  private UUID prerequisiteId;
  private UUID requiredSpaceId;
  private Person studentPerson;
  private Course course;

  @BeforeEach
  void setUp() {
    eligibility = mock(AcademicEligibilityService.class);
    authorization = mock(ScopedAuthorizationService.class);
    prerequisites = mock(PrerequisiteRepository.class);
    exceptions = mock(AcademicEnrollmentExceptionRepository.class);
    people = mock(PersonRepository.class);
    platformAccounts = mock(PlatformAccountRepository.class);
    audit = mock(AuditEventRecorder.class);
    service =
        new AcademicEnrollmentExceptionService(
            eligibility,
            authorization,
            prerequisites,
            exceptions,
            people,
            platformAccounts,
            audit,
            Clock.fixed(NOW, ZoneOffset.UTC));

    institutionId = UUID.randomUUID();
    trainingPathId = UUID.randomUUID();
    studentPersonId = UUID.randomUUID();
    authorityPersonId = UUID.randomUUID();
    prerequisiteId = UUID.randomUUID();
    requiredSpaceId = UUID.randomUUID();

    studentPerson = mock(Person.class);
    when(studentPerson.getId()).thenReturn(studentPersonId);

    final var path = mock(TrainingPath.class);
    when(path.getId()).thenReturn(trainingPathId);
    final var plan = mock(StudyPlan.class);
    when(plan.getTrainingPath()).thenReturn(path);
    final var academicSpace = mock(AcademicSpace.class);
    when(academicSpace.getName()).thenReturn("Audioperceptiva II");
    final var studyPlanSpace = mock(StudyPlanSpace.class);
    when(studyPlanSpace.getAcademicSpace()).thenReturn(academicSpace);
    course = mock(Course.class);
    when(course.getId()).thenReturn(UUID.randomUUID());
    when(course.getStudyPlan()).thenReturn(plan);
    when(course.getStudyPlanSpace()).thenReturn(studyPlanSpace);
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void blocksByDefaultAndReportsUnmetPrerequisites() {
    when(eligibility.evaluate(institutionId, studentPersonId, course))
        .thenReturn(unmetEligibility());

    assertThatThrownBy(
            () -> service.resolveForEnrollment(institutionId, studentPerson, course, null))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessageContaining("Audioperceptiva I (Aprobada)")
        .hasMessageContaining("Instrumento I (Regularizada)");

    verifyNoInteractions(exceptions, audit);
  }

  @Test
  void rejectsExceptionRequestWhenUserLacksPermission() {
    authenticateInstitutionalUser(authorityPersonId, institutionId);
    when(eligibility.evaluate(institutionId, studentPersonId, course))
        .thenReturn(unmetEligibility());
    when(authorization.isPlatformAdministrator()).thenReturn(false);
    when(authorization.access(PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION))
        .thenReturn(PermissionAccess.none());

    assertThatThrownBy(
            () ->
                service.resolveForEnrollment(
                    institutionId, studentPerson, course, "Resolución directiva 12/2026"))
        .isInstanceOf(PrerequisiteExceptionForbiddenException.class)
        .hasMessage(PrerequisiteExceptionMessages.EXCEPTION_PERMISSION_DENIED);
  }

  @Test
  void rejectsExceptionRequestWhenPermissionOnlyCoversAnotherTrainingPath() {
    authenticateInstitutionalUser(authorityPersonId, institutionId);
    when(eligibility.evaluate(institutionId, studentPersonId, course))
        .thenReturn(unmetEligibility());
    when(authorization.isPlatformAdministrator()).thenReturn(false);
    when(authorization.access(PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION))
        .thenReturn(new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of(UUID.randomUUID())));

    assertThatThrownBy(
            () ->
                service.resolveForEnrollment(
                    institutionId, studentPerson, course, "Resolución directiva 12/2026"))
        .isInstanceOf(PrerequisiteExceptionForbiddenException.class);
  }

  @Test
  void rejectsBlankReasonEvenWithPermission() {
    authenticateInstitutionalUser(authorityPersonId, institutionId);
    when(eligibility.evaluate(institutionId, studentPersonId, course))
        .thenReturn(unmetEligibility());
    when(authorization.isPlatformAdministrator()).thenReturn(false);
    when(authorization.access(PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION))
        .thenReturn(PermissionAccess.institution());

    assertThatThrownBy(
            () -> service.resolveForEnrollment(institutionId, studentPerson, course, "   "))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessage(PrerequisiteExceptionMessages.EXCEPTION_REASON_REQUIRED);
  }

  @Test
  void rejectsUnnecessaryExceptionWhenPrerequisitesAreAlreadySatisfied() {
    when(eligibility.evaluate(institutionId, studentPersonId, course))
        .thenReturn(new AcademicEligibilityResponse(true, List.of()));

    assertThatThrownBy(
            () ->
                service.resolveForEnrollment(
                    institutionId, studentPerson, course, "Motivo innecesario"))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessage(PrerequisiteExceptionMessages.EXCEPTION_NOT_NEEDED);
  }

  @Test
  void authorizesAndPersistsExceptionsWithAuditTrail() {
    authenticateInstitutionalUser(authorityPersonId, institutionId);
    final var singleUnmet =
        new AcademicRequirementResponse(
            prerequisiteId,
            requiredSpaceId,
            "Audioperceptiva I",
            RequiredCondition.PASSED,
            List.of(),
            false);
    when(eligibility.evaluate(institutionId, studentPersonId, course))
        .thenReturn(new AcademicEligibilityResponse(false, List.of(singleUnmet)));
    when(authorization.isPlatformAdministrator()).thenReturn(false);
    when(authorization.access(PermissionCode.COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION))
        .thenReturn(new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of(trainingPathId)));

    final var authority = mock(Person.class);
    when(authority.getId()).thenReturn(authorityPersonId);
    when(authority.getFirstName()).thenReturn("Laura");
    when(authority.getLastName()).thenReturn("Directora");
    when(authority.isDeleted()).thenReturn(false);
    when(people.findByIdAndInstitution_Id(authorityPersonId, institutionId))
        .thenReturn(Optional.of(authority));

    final var pending =
        service.resolveForEnrollment(
            institutionId, studentPerson, course, "  Aprobado por dirección académica  ");

    assertThat(pending).isNotNull();
    assertThat(pending.reason()).isEqualTo("Aprobado por dirección académica");
    assertThat(pending.authorityPersonId()).isEqualTo(authorityPersonId);
    assertThat(pending.authorityName()).isEqualTo("Laura Directora");
    assertThat(pending.prerequisiteIds()).containsExactly(prerequisiteId);

    final var institution = mock(Institution.class);
    final var student = mock(Student.class);
    when(student.getPerson()).thenReturn(studentPerson);
    final var enrollmentId = UUID.randomUUID();
    final var enrollment = mock(CourseEnrollment.class);
    when(enrollment.getId()).thenReturn(enrollmentId);
    when(enrollment.getStudent()).thenReturn(student);
    when(enrollment.getCourse()).thenReturn(course);

    final var requiredSpace = mock(StudyPlanSpace.class);
    when(requiredSpace.getId()).thenReturn(requiredSpaceId);
    final var prerequisite = mock(Prerequisite.class);
    when(prerequisite.getId()).thenReturn(prerequisiteId);
    when(prerequisite.getRequiredStudyPlanSpace()).thenReturn(requiredSpace);
    when(prerequisite.getRequiredCondition()).thenReturn(RequiredCondition.PASSED);

    when(prerequisites.findAllById(List.of(prerequisiteId))).thenReturn(List.of(prerequisite));
    when(exceptions.saveAll(any()))
        .thenAnswer(invocation -> invocation.<List<AcademicEnrollmentException>>getArgument(0));

    final var saved = service.persistAll(institution, enrollment, pending);

    assertThat(saved).hasSize(1);
    final var savedException = saved.getFirst();
    assertThat(savedException.getCourseEnrollment()).isSameAs(enrollment);
    assertThat(savedException.getPerson()).isSameAs(studentPerson);
    assertThat(savedException.getCourse()).isSameAs(course);
    assertThat(savedException.getPrerequisite()).isSameAs(prerequisite);
    assertThat(savedException.getReason()).isEqualTo("Aprobado por dirección académica");
    assertThat(savedException.getAuthorityPersonId()).isEqualTo(authorityPersonId);
    assertThat(savedException.getAuthorityName()).isEqualTo("Laura Directora");
    assertThat(savedException.getAuthorizedAt()).isEqualTo(NOW);

    verify(audit)
        .recordSnapshotChange(
            eq(institution),
            eq(studentPersonId),
            eq(EnrollmentAuditAction.COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION_AUTHORIZED),
            eq(CourseEnrollment.AUDIT_TYPE),
            eq(enrollmentId),
            eq("Excepción de correlatividades"),
            any(),
            any());
  }

  private AcademicEligibilityResponse unmetEligibility() {
    return new AcademicEligibilityResponse(
        false,
        List.of(
            new AcademicRequirementResponse(
                prerequisiteId,
                requiredSpaceId,
                "Audioperceptiva I",
                RequiredCondition.PASSED,
                List.of(),
                false),
            new AcademicRequirementResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Instrumento I",
                RequiredCondition.REGULAR,
                List.of(),
                false)));
  }

  private static void authenticateInstitutionalUser(final UUID personId, final UUID institutionId) {
    final var principal =
        new JwtAuthenticatedUser(
            UUID.randomUUID(), personId, "30111222", institutionId, UUID.randomUUID(), "token-1");
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken(principal, null));
  }
}
