package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicLevel;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantEducationBackground;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplicationCourse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentPeriod;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentSource;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentPeriodStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetStudentDemographicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Country;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
import ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData;
import ar.edu.utn.frvm.typeit.bemol_api.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class StudentDemographicReportPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  private static final LocalDate REF_DATE = LocalDate.of(2026, 6, 30);

  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired GetStudentDemographicReportUseCase demographicReport;

  private Fixture f =
      new Fixture(
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0));

  @BeforeEach
  void seedScenario() {
    f =
        tx(
            () -> {
              final var institution =
                  InstitutionalTestData.createInstitution(em, "demo-rep-" + UUID.randomUUID());
              final var reader = persist(InstitutionalTestData.person(institution, "45000001"));

              final var argentina = findOrCreateCountry("Argentina", "AR");
              final var uruguay = findOrCreateCountry("Uruguay", "UY");

              final var year2026 = year(institution, 2026);
              final var year2025 = year(institution, 2025);
              final var period2026 =
                  persist(
                      EnrollmentPeriod.builder()
                          .institution(institution)
                          .academicYear(year2026)
                          .name("Inscripciones 2026")
                          .startDate(Instant.parse("2026-02-01T00:00:00Z"))
                          .endDate(Instant.parse("2026-03-31T23:59:59Z"))
                          .status(EnrollmentPeriodStatus.OPEN)
                          .scopeConfigured(false)
                          .build());

              final var profesorado =
                  persist(TrainingPath.create(institution, "Profesorado", null));
              final var planProf = activePlan(institution, profesorado, "Plan Profesorado");
              final var levelProf1 = persist(AcademicLevel.create(planProf, "Nivel 1", 1, null));
              final var levelProf2 = persist(AcademicLevel.create(planProf, "Nivel 2", 2, null));

              final var cav = persist(TrainingPath.create(institution, "CAV", null));
              final var planCav = activePlan(institution, cav, "Plan CAV");
              final var levelCav1 = persist(AcademicLevel.create(planCav, "Nivel 1", 1, null));

              final var spaceA = space(institution, "Armonía");
              final var spaceB = space(institution, "Audioperceptiva");

              final var profL1A = placement(institution, planProf, spaceA, levelProf1, 1);
              final var profL1B = placement(institution, planProf, spaceB, levelProf1, 2);
              final var cavL1A = placement(institution, planCav, spaceA, levelCav1, 1);

              final var profClass1 = courseClass(profL1A, year2026, 1);
              final var profClass2 = courseClass(profL1B, year2026, 1);
              final var cavClass1 = courseClass(cavL1A, year2026, 1);

              // S1 (Profesorado, enrolled in TWO courses -> counted ONCE):
              // Male, Argentina, 20 on REF_DATE (18 a 24), Secondary completed
              final var p1 =
                  person(
                      institution, "45000101", REF_DATE.minusYears(20), PersonSex.MALE, argentina);
              final var s1 = student(institution, p1, "45000101");
              final var appS1 =
                  approvedApplication(
                      institution,
                      p1,
                      profesorado,
                      year2026,
                      period2026,
                      false,
                      EducationLevel.SECONDARY,
                      true);
              enroll(s1, profClass1, appS1);
              enroll(s1, profClass2, appS1);

              // S2 (Profesorado, manual enrollment with fallback application education):
              // Female, Uruguay, 17 on REF_DATE (turns 18 day after -> 15 a 17), Secondary in
              // progress
              final var p2 =
                  person(
                      institution,
                      "45000102",
                      REF_DATE.minusYears(18).plusDays(1),
                      PersonSex.FEMALE,
                      uruguay);
              final var s2 = student(institution, p2, "45000102");
              approvedApplication(
                  institution,
                  p2,
                  profesorado,
                  year2026,
                  null,
                  true,
                  EducationLevel.SECONDARY,
                  null);
              enroll(s2, profClass1, null);

              // S3 (CAV): missing sex, missing birthDate, missing education, Argentina -> No
              // informado
              final var p3 = person(institution, "45000103", null, null, argentina);
              final var s3 = student(institution, p3, "45000103");
              enroll(s3, cavClass1, null);

              // S4 (Withdrawn in Profesorado): must NOT be counted
              final var p4 =
                  person(
                      institution, "45000104", REF_DATE.minusYears(22), PersonSex.MALE, argentina);
              final var s4 = student(institution, p4, "45000104");
              enroll(s4, profClass1, null)
                  .withdraw(CourseEnrollmentStatus.WITHDRAWN, Instant.now(), null, "Baja");

              // P5 (Only submitted application, no effective CourseEnrollment): must NOT be counted
              final var p5 =
                  person(
                      institution, "45000105", REF_DATE.minusYears(23), PersonSex.MALE, argentina);
              persist(
                  EnrollmentApplication.builder()
                      .institution(institution)
                      .applicantPerson(p5)
                      .trainingPathId(profesorado.getId())
                      .academicYear(year2026)
                      .status(EnrollmentApplicationStatus.SUBMITTED)
                      .build());

              em.flush();

              return new Fixture(
                  institution.getId(),
                  reader.getId(),
                  year2026.getId(),
                  year2025.getId(),
                  profesorado.getId(),
                  cav.getId(),
                  levelProf1.getId(),
                  levelProf2.getId());
            });
  }

  @AfterEach
  void clearPrincipal() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void aggregatesCombinedAndIndependentTrainingPathsWithoutDuplicatingStudents() {
    grant(null);

    // Combined Profesorado + CAV in 2026: 3 unique effective students (S1, S2, S3); S4 & P5
    // excluded
    final var combined =
        demographicReport.execute(f.institutionId(), f.year2026Id(), null, null, REF_DATE);

    assertThat(combined.totalUniqueStudents()).isEqualTo(3);
    assertThat(combined.highlights().maleCount()).isEqualTo(1);
    assertThat(combined.highlights().argentinianCount()).isEqualTo(2);
    assertThat(combined.highlights().secondaryCompletedCount()).isEqualTo(1);

    assertThat(combined.byLevel())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("Nivel 1", 3));
    assertThat(combined.bySex())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("Femenino", 1), tuple("Masculino", 1), tuple("No informado", 1));
    assertThat(combined.byNationality())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("Argentina", 2), tuple("Uruguay", 1));
    assertThat(combined.bySecondaryEducation())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(
            tuple("Secundario completo", 1),
            tuple("Secundario en curso", 1),
            tuple("No informado", 1));
    assertThat(combined.byAgeRange())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(
            tuple("15 a 17 años", 1), tuple("18 a 24 años", 1), tuple("No informado", 1));

    // Independent Profesorado + Level 1 -> S1 (counted once across 2 courses) and S2
    final var profOnly =
        demographicReport.execute(
            f.institutionId(), f.year2026Id(), f.profesoradoId(), f.levelProf1Id(), REF_DATE);
    assertThat(profOnly.totalUniqueStudents()).isEqualTo(2);
    assertThat(profOnly.highlights().maleCount()).isEqualTo(1);
    assertThat(profOnly.highlights().argentinianCount()).isEqualTo(1);
    assertThat(profOnly.highlights().secondaryCompletedCount()).isEqualTo(1);

    // Independent CAV -> only S3 (missing sex, birthDate, education -> No informado)
    final var cavOnly =
        demographicReport.execute(f.institutionId(), f.year2026Id(), f.cavId(), null, REF_DATE);
    assertThat(cavOnly.totalUniqueStudents()).isEqualTo(1);
    assertThat(cavOnly.bySex())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("No informado", 1));
    assertThat(cavOnly.byAgeRange())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("No informado", 1));
  }

  @Test
  void reportsEmptyCombinationAndEnforcesAuthorizationScope() {
    grant(null);

    // Level 2 has no students in 2026; 2025 has no students
    final var emptyLevel =
        demographicReport.execute(
            f.institutionId(), f.year2026Id(), f.profesoradoId(), f.levelProf2Id(), REF_DATE);
    assertThat(emptyLevel.totalUniqueStudents()).isZero();
    assertThat(emptyLevel.bySex()).isEmpty();

    final var emptyYear =
        demographicReport.execute(f.institutionId(), f.year2025Id(), null, null, REF_DATE);
    assertThat(emptyYear.totalUniqueStudents()).isZero();

    // Unauthorized user U0 without COURSE_ENROLLMENT_READ
    final UUID u0PersonId =
        tx(
            () ->
                persist(
                        InstitutionalTestData.person(
                            em.getReference(Institution.class, f.institutionId()), "45009999"))
                    .getId());
    authenticate(u0PersonId);

    final var unauthorized =
        demographicReport.execute(f.institutionId(), f.year2026Id(), null, null, REF_DATE);
    assertThat(unauthorized.totalUniqueStudents()).isZero();
    assertThat(unauthorized.bySex()).isEmpty();

    // Training-path scoped user (only CAV) sees only S3 and gets empty for Profesorado
    grant(f.cavId());

    final var scopedAll =
        demographicReport.execute(f.institutionId(), f.year2026Id(), null, null, REF_DATE);
    assertThat(scopedAll.totalUniqueStudents()).isEqualTo(1);

    final var scopedForbidden =
        demographicReport.execute(
            f.institutionId(), f.year2026Id(), f.profesoradoId(), null, REF_DATE);
    assertThat(scopedForbidden.totalUniqueStudents()).isZero();
  }

  private Country findOrCreateCountry(final String name, final String code) {
    final var existing =
        em.createQuery("SELECT c FROM Country c WHERE LOWER(c.name) = LOWER(:name)", Country.class)
            .setParameter("name", name)
            .getResultList();
    if (!existing.isEmpty()) {
      return existing.getFirst();
    }
    return persist(Country.builder().name(name).isoCode(code).build());
  }

  private Person person(
      final Institution institution,
      final String dni,
      final @Nullable LocalDate birthDate,
      final @Nullable PersonSex sex,
      final Country nationality) {
    final var builder =
        Person.builder()
            .institution(institution)
            .firstName("Nombre")
            .lastName("Apellido")
            .documentNumber(dni)
            .email(dni + "@example.com")
            .phoneNumber("03534100000")
            .nationalityCountry(nationality);
    if (birthDate != null) {
      builder.birthDate(birthDate);
    }
    if (sex != null) {
      builder.sex(sex);
    }
    return persist(builder.build());
  }

  private Student student(final Institution institution, final Person person, final String dni) {
    return persist(
        Student.builder()
            .institution(institution)
            .person(person)
            .fileNumber("LEG-" + dni)
            .enrollmentDate(LocalDate.of(2026, 1, 1))
            .build());
  }

  private EnrollmentApplication approvedApplication(
      final Institution institution,
      final Person person,
      final TrainingPath path,
      final AcademicYear year,
      final @Nullable EnrollmentPeriod period,
      final Boolean studying,
      final EducationLevel level,
      final @Nullable Boolean secondaryCompleted) {
    final var app =
        persist(
            EnrollmentApplication.builder()
                .institution(institution)
                .applicantPerson(person)
                .trainingPathId(path.getId())
                .academicYear(year)
                .enrollmentPeriod(period)
                .status(EnrollmentApplicationStatus.APPROVED)
                .build());
    final var education = ApplicantEducationBackground.builder().enrollmentApplication(app).build();
    education.updateSchooling(studying, level, "Escuela", null, null, secondaryCompleted, null);
    persist(education);
    return app;
  }

  private StudyPlan activePlan(
      final Institution institution, final TrainingPath path, final String name) {
    final var plan =
        persist(StudyPlan.create(institution, path, name, LocalDate.of(2020, 1, 1), null));
    plan.activate();
    return plan;
  }

  private AcademicYear year(final Institution institution, final int year) {
    return persist(
        AcademicYear.create(
            institution,
            year,
            LocalDate.of(year, 1, 1),
            LocalDate.of(year, 12, 31),
            LocalDate.of(year, 1, 1)));
  }

  private AcademicSpace space(final Institution institution, final String name) {
    return persist(
        AcademicSpace.create(
            institution, name, null, AcademicSpaceType.SUBJECT, AcademicSpaceFormat.GRUPAL, false));
  }

  private StudyPlanSpace placement(
      final Institution institution,
      final StudyPlan plan,
      final AcademicSpace space,
      final AcademicLevel level,
      final int order) {
    return persist(
        StudyPlanSpace.create(
            institution,
            plan,
            space,
            level,
            RequirementType.REQUIRED,
            order,
            ApprovalMode.PROMOTION));
  }

  private CourseClass courseClass(
      final StudyPlanSpace placement, final AcademicYear year, final int classNumber) {
    final var course = persist(Course.create(placement.getInstitution(), placement, year, null));
    return persist(CourseClass.create(placement.getInstitution(), course, classNumber));
  }

  private CourseEnrollment enroll(
      final Student student,
      final CourseClass courseClass,
      final @Nullable EnrollmentApplication app) {
    final var enrollment =
        CourseEnrollment.create(
            courseClass.getInstitution(),
            student,
            courseClass.getCourse(),
            courseClass,
            app == null ? CourseEnrollmentSource.MANUAL : CourseEnrollmentSource.APPLICATION,
            app,
            Instant.now());
    if (app != null) {
      final var selection =
          persist(
              EnrollmentApplicationCourse.create(
                  courseClass.getInstitution(), app, courseClass.getCourse(), null));
      enrollment.assignApplicationCourse(selection);
    }
    return persist(enrollment);
  }

  private void grant(final @Nullable UUID onlyPath) {
    final UUID role = UUID.randomUUID();
    final UUID assignment = UUID.randomUUID();
    final UUID personId =
        onlyPath == null
            ? f.readerId()
            : tx(
                () ->
                    persist(
                            InstitutionalTestData.person(
                                em.getReference(Institution.class, f.institutionId()), "45008888"))
                        .getId());
    tx(
        () -> {
          jdbcTemplate.update(
              "INSERT INTO roles (role_id, code, name, scope, is_system, institution_id, created_at, updated_at) VALUES (?, ?, ?, 'INSTITUTION', false, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              role,
              "DEMO_REP_" + role,
              "Reportes Demografia " + role,
              f.institutionId());
          jdbcTemplate.update(
              "INSERT INTO role_permissions (role_id, permission_id) SELECT ?, permission_id FROM permissions WHERE code = ?",
              role,
              PermissionCode.COURSE_ENROLLMENT_READ.getCode());
          jdbcTemplate.update(
              "INSERT INTO person_role_assignments (person_role_assignment_id, person_id, role_id, institution_id, created_at, updated_at) VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              assignment,
              personId,
              role,
              f.institutionId());
          if (onlyPath != null) {
            jdbcTemplate.update(
                "UPDATE person_role_assignments SET access_scope = 'TRAINING_PATHS' WHERE person_role_assignment_id = ?",
                assignment);
            jdbcTemplate.update(
                "INSERT INTO person_role_assignment_training_paths (person_role_assignment_id, training_path_id) VALUES (?, ?)",
                assignment,
                onlyPath);
          }
          return assignment;
        });
    authenticate(personId);
  }

  private void authenticate(final UUID personId) {
    final var principal =
        JwtAuthenticatedUser.builder()
            .userId(UUID.randomUUID())
            .personId(personId)
            .institutionId(f.institutionId())
            .build();
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
  }

  private <T> T tx(final Supplier<T> action) {
    return requireNonNull(new TransactionTemplate(transactions).execute(status -> action.get()));
  }

  private <T> T persist(final T entity) {
    em.persist(entity);
    return entity;
  }

  private record Fixture(
      UUID institutionId,
      UUID readerId,
      UUID year2026Id,
      UUID year2025Id,
      UUID profesoradoId,
      UUID cavId,
      UUID levelProf1Id,
      UUID levelProf2Id) {}
}
