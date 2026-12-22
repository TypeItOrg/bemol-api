package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Prerequisite;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicYearStatus;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequiredCondition;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementStage;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.entities.Role;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.entities.RolePermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.RoleScope;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.SystemRoleCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.interfaces.PermissionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AssignPersonSystemRoleUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.InstitutionRoleProvisioner;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseWithdrawalType;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.PrerequisiteExceptionForbiddenException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.PrerequisiteExceptionMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CourseScheduleAssignmentRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CreateManualCourseEnrollmentRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.WithdrawCourseEnrollmentRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.AcademicEligibilityService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetCourseEnrollmentEligibilityUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class PrerequisiteExceptionPostgresIntegrationTest extends DatabaseMigrationTestSupport {
  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired CourseEnrollmentService enrollments;
  @Autowired GetCourseEnrollmentEligibilityUseCase eligibilityUseCase;
  @Autowired AcademicEligibilityService eligibilityService;
  @Autowired InstitutionRoleProvisioner roles;
  @Autowired AssignPersonSystemRoleUseCase assignRole;
  @Autowired PermissionRepository permissionRepository;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void blocksByDefaultAndAllowsAuthorizedExceptionScopedStrictlyToSingleEnrollment() {
    final var f = setupFixture(1);

    authenticateAs(f.administrativePersonId(), f.institutionId());
    final var eligibility =
        eligibilityUseCase.execute(f.institutionId(), f.studentId(), f.targetCourseId());
    assertThat(eligibility.eligible()).isFalse();
    assertThat(eligibility.requirements())
        .singleElement()
        .satisfies(
            req -> {
              assertThat(req.academicSpaceName()).isEqualTo("Audioperceptiva I");
              assertThat(req.requiredCondition()).isEqualTo(RequiredCondition.PASSED);
              assertThat(req.satisfied()).isFalse();
            });

    final var defaultRequest =
        new CreateManualCourseEnrollmentRequest(
            f.studentId(),
            f.targetCourseId(),
            f.targetClassId(),
            List.of(new CourseScheduleAssignmentRequest(f.targetScheduleId(), null)),
            null,
            null,
            null);

    assertThatThrownBy(
            () ->
                enrollments.createManual(
                    f.institutionId(), defaultRequest, f.administrativePersonId()))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessageContaining("Audioperceptiva I (Aprobada)");

    final var unauthorizedExceptionRequest =
        new CreateManualCourseEnrollmentRequest(
            f.studentId(),
            f.targetCourseId(),
            f.targetClassId(),
            List.of(new CourseScheduleAssignmentRequest(f.targetScheduleId(), null)),
            null,
            null,
            "Intento sin permiso");

    assertThatThrownBy(
            () ->
                enrollments.createManual(
                    f.institutionId(), unauthorizedExceptionRequest, f.administrativePersonId()))
        .isInstanceOf(PrerequisiteExceptionForbiddenException.class);

    authenticateAs(f.authorityPersonId(), f.institutionId());
    final var blankReasonRequest =
        new CreateManualCourseEnrollmentRequest(
            f.studentId(),
            f.targetCourseId(),
            f.targetClassId(),
            List.of(new CourseScheduleAssignmentRequest(f.targetScheduleId(), null)),
            null,
            null,
            "   ");

    assertThatThrownBy(
            () ->
                enrollments.createManual(
                    f.institutionId(), blankReasonRequest, f.authorityPersonId()))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessage(PrerequisiteExceptionMessages.EXCEPTION_REASON_REQUIRED);

    final var authorizedRequest =
        new CreateManualCourseEnrollmentRequest(
            f.studentId(),
            f.targetCourseId(),
            f.targetClassId(),
            List.of(new CourseScheduleAssignmentRequest(f.targetScheduleId(), null)),
            null,
            null,
            "Autorizado por evaluación diagnóstica");

    final var created =
        enrollments.createManual(f.institutionId(), authorizedRequest, f.authorityPersonId());

    assertThat(created.prerequisiteExceptions()).hasSize(1);
    final var exceptionDto = created.prerequisiteExceptions().getFirst();
    assertThat(exceptionDto.prerequisiteId()).isEqualTo(f.prerequisiteId());
    assertThat(exceptionDto.requiredAcademicSpaceName()).isEqualTo("Audioperceptiva I");
    assertThat(exceptionDto.requiredCondition()).isEqualTo(RequiredCondition.PASSED);
    assertThat(exceptionDto.reason()).isEqualTo("Autorizado por evaluación diagnóstica");
    assertThat(exceptionDto.authorityName()).isEqualTo("Laura Directora");
    assertThat(exceptionDto.authorizedAt()).isNotNull();

    final var fetched = enrollments.get(f.institutionId(), created.id());
    assertThat(fetched.prerequisiteExceptions()).hasSize(1);

    final Integer persistedCount =
        jdbcTemplate.queryForObject(
            "SELECT count(*) FROM academic_enrollment_exceptions WHERE course_enrollment_id = ?",
            Integer.class,
            created.id());
    assertThat(persistedCount).isEqualTo(1);

    final var auditActions =
        jdbcTemplate.queryForList(
            "SELECT action FROM audit_events WHERE entity_id = ?", String.class, created.id());
    assertThat(auditActions)
        .contains(
            "COURSE_ENROLLMENT_CREATED", "COURSE_ENROLLMENT_PREREQUISITE_EXCEPTION_AUTHORIZED");

    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    "UPDATE academic_enrollment_exceptions SET reason = 'alterado' WHERE course_enrollment_id = ?",
                    created.id()))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    "DELETE FROM academic_enrollment_exceptions WHERE course_enrollment_id = ?",
                    created.id()))
        .isInstanceOf(DataIntegrityViolationException.class);

    // Exception does not alter plan rules or authorize a second enrollment after withdrawal.
    enrollments.withdraw(
        f.institutionId(),
        created.id(),
        new WithdrawCourseEnrollmentRequest(CourseWithdrawalType.VOLUNTARY, "Cambio de turno", 0L),
        f.authorityPersonId());

    final var secondEligibility =
        eligibilityUseCase.execute(f.institutionId(), f.studentId(), f.targetCourseId());
    assertThat(secondEligibility.eligible()).isFalse();

    assertThatThrownBy(
            () ->
                enrollments.createManual(f.institutionId(), defaultRequest, f.authorityPersonId()))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessageContaining("Audioperceptiva I (Aprobada)");
  }

  @Test
  void exceptionDoesNotBypassCapacityValidation() {
    final var f = setupFixture(1);
    authenticateAs(f.authorityPersonId(), f.institutionId());

    final var firstAuthorized =
        new CreateManualCourseEnrollmentRequest(
            f.studentId(),
            f.targetCourseId(),
            f.targetClassId(),
            List.of(new CourseScheduleAssignmentRequest(f.targetScheduleId(), null)),
            null,
            null,
            "Primera excepción");
    enrollments.createManual(f.institutionId(), firstAuthorized, f.authorityPersonId());

    final var secondAuthorized =
        new CreateManualCourseEnrollmentRequest(
            f.secondStudentId(),
            f.targetCourseId(),
            f.targetClassId(),
            List.of(new CourseScheduleAssignmentRequest(f.targetScheduleId(), null)),
            null,
            null,
            "Excepción con cupo lleno");

    assertThatThrownBy(
            () ->
                enrollments.createManual(
                    f.institutionId(), secondAuthorized, f.authorityPersonId()))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessage(EnrollmentMessages.COURSE_CAPACITY_EXCEEDED);
  }

  private void authenticateAs(final UUID personId, final UUID institutionId) {
    final var principal =
        new JwtAuthenticatedUser(
            UUID.randomUUID(), personId, "30111222", institutionId, UUID.randomUUID(), "token-1");
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken(principal, null));
  }

  private Fixture setupFixture(final int capacity) {
    return requireNonNull(
        tx(
            () -> {
              final Institution institution =
                  InstitutionalTestData.createInstitution(em, "exc-" + UUID.randomUUID());
              roles.provision(institution);

              final var path = persist(TrainingPath.create(institution, "Profesorado", null));
              final var plan =
                  persist(
                      StudyPlan.create(
                          institution, path, "Plan 2026", LocalDate.of(2026, 1, 1), null));
              plan.activate();

              final var requiredSpace =
                  persist(
                      AcademicSpace.create(
                          institution,
                          "Audioperceptiva I",
                          null,
                          AcademicSpaceType.SUBJECT,
                          AcademicSpaceFormat.GRUPAL,
                          false));
              final var targetSpace =
                  persist(
                      AcademicSpace.create(
                          institution,
                          "Audioperceptiva II",
                          null,
                          AcademicSpaceType.SUBJECT,
                          AcademicSpaceFormat.GRUPAL,
                          false));

              final var requiredPlacement =
                  persist(
                      StudyPlanSpace.create(
                          institution,
                          plan,
                          requiredSpace,
                          null,
                          RequirementType.REQUIRED,
                          1,
                          ApprovalMode.PROMOTION));
              final var targetPlacement =
                  persist(
                      StudyPlanSpace.create(
                          institution,
                          plan,
                          targetSpace,
                          null,
                          RequirementType.REQUIRED,
                          2,
                          ApprovalMode.PROMOTION));

              final var prerequisite =
                  persist(
                      Prerequisite.create(
                          plan,
                          targetPlacement,
                          requiredPlacement,
                          RequirementStage.TO_ENROLL,
                          RequiredCondition.PASSED));

              final var year =
                  persist(
                      AcademicYear.create(
                          institution,
                          2026,
                          LocalDate.of(2026, 1, 1),
                          LocalDate.of(2026, 12, 31),
                          LocalDate.of(2026, 1, 1)));
              year.transitionTo(AcademicYearStatus.ACTIVE);

              final var targetCourse =
                  persist(Course.create(institution, targetPlacement, year, null));
              final var targetClass = persist(CourseClass.create(institution, targetCourse, 1));
              final var day =
                  persist(
                      CourseClassDay.create(
                          institution, targetClass, CourseDay.TUESDAY, capacity, null));
              final var schedule =
                  persist(
                      CourseClassSchedule.create(
                          institution, day, LocalTime.of(14, 0), LocalTime.of(16, 0)));

              final var administrativeRole =
                  persist(
                      Role.builder()
                          .scope(RoleScope.INSTITUTION)
                          .code("STAFF_NO_EXCEPTION")
                          .name("Administrativo sin excepción")
                          .system(false)
                          .institution(institution)
                          .build());
              for (final var permCode :
                  List.of(
                      PermissionCode.COURSE_ENROLLMENT_READ,
                      PermissionCode.COURSE_ENROLLMENT_CREATE)) {
                final var permission =
                    permissionRepository.findByCode(permCode.getCode()).orElseThrow();
                persist(RolePermission.of(administrativeRole, permission));
              }

              final var administrativePerson =
                  persistPerson(institution, "Carlos", "Admin", "31111111");
              assignRole.execute(administrativePerson, administrativeRole, false);

              final var authorityPerson =
                  persistPerson(institution, "Laura", "Directora", "32222222");
              assignRole.execute(authorityPerson, SystemRoleCode.INSTITUTIONAL_AUTHORITY, false);

              final var studentPerson = persistPerson(institution, "Ana", "Estudiante", "33333333");
              final var student =
                  persist(
                      Student.builder()
                          .institution(institution)
                          .person(studentPerson)
                          .fileNumber("LEG-001")
                          .enrollmentDate(LocalDate.of(2026, 1, 1))
                          .build());

              final var secondPerson = persistPerson(institution, "Luis", "Estudiante", "34444444");
              final var secondStudent =
                  persist(
                      Student.builder()
                          .institution(institution)
                          .person(secondPerson)
                          .fileNumber("LEG-002")
                          .enrollmentDate(LocalDate.of(2026, 1, 1))
                          .build());

              em.flush();

              return new Fixture(
                  institution.getId(),
                  targetCourse.getId(),
                  targetClass.getId(),
                  schedule.getId(),
                  prerequisite.getId(),
                  administrativePerson.getId(),
                  authorityPerson.getId(),
                  student.getId(),
                  secondStudent.getId());
            }));
  }

  private Person persistPerson(
      final Institution institution,
      final String firstName,
      final String lastName,
      final String documentNumber) {
    final var country = institution.getCity().getProvince().getCountry();
    final var person =
        Person.builder()
            .institution(institution)
            .firstName(firstName)
            .lastName(lastName)
            .documentNumber(documentNumber)
            .phoneNumber("3534000000")
            .nationalityCountry(country)
            .build();
    return persist(person);
  }

  private <T> T tx(final Supplier<T> action) {
    return new TransactionTemplate(transactions).execute(status -> action.get());
  }

  private <T> T persist(final T entity) {
    em.persist(entity);
    return entity;
  }

  private record Fixture(
      UUID institutionId,
      UUID targetCourseId,
      UUID targetClassId,
      UUID targetScheduleId,
      UUID prerequisiteId,
      UUID administrativePersonId,
      UUID authorityPersonId,
      UUID studentId,
      UUID secondStudentId) {}
}
