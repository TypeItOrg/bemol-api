package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicLevel;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Instrument;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.InstrumentIcon;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.common.time.BusinessDateProvider;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantEducationBackground;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantPreference;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplicationCourse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentPeriod;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentPeriodStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetDetailedEnrollmentReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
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
class DetailedEnrollmentReportPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired GetDetailedEnrollmentReportUseCase detailedReport;
  @Autowired BusinessDateProvider businessDateProvider;

  private Fixture f =
      new Fixture(
          new UUID(0, 0),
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
    final LocalDate reportDate = businessDateProvider.today();

    f =
        tx(
            () -> {
              final var institution =
                  InstitutionalTestData.createInstitution(em, "enr-rep-" + UUID.randomUUID());
              final var reader = persist(InstitutionalTestData.person(institution, "44000001"));

              final var year2026 = year(institution, 2026);
              final var year2025 = year(institution, 2025);
              final var period2026 = period(institution, year2026, "Inscripción 2026");
              final var period2025 = period(institution, year2025, "Inscripción 2025");

              final var t1 = persist(TrainingPath.create(institution, "Profesorado", null));
              final var planT1 = activePlan(institution, t1, "Plan Profesorado");
              final var level1 = persist(AcademicLevel.create(planT1, "Nivel 1", 1, null));

              final var t2 = persist(TrainingPath.create(institution, "CAV", null));
              final var planT2 = activePlan(institution, t2, "Plan CAV");
              final var levelT2 = persist(AcademicLevel.create(planT2, "Nivel 1", 1, null));

              final var piano =
                  persist(Instrument.create(institution, "Piano", null, InstrumentIcon.PIANO));

              final var armoniaSpace = space(institution, "Armonía", false);
              final var pianoSpace = space(institution, "Instrumento I", true);
              final var audioSpace = space(institution, "Audioperceptiva", false);

              final var armoniaT1 = placement(institution, planT1, armoniaSpace, level1, 1);
              final var pianoT1 = placement(institution, planT1, pianoSpace, level1, 2);
              final var audioT1 = placement(institution, planT1, audioSpace, level1, 3);
              final var audioT2 = placement(institution, planT2, audioSpace, levelT2, 1);

              final var armoniaCourse2026 =
                  persist(Course.create(institution, armoniaT1, year2026, null));
              final var pianoCourse2026 =
                  persist(Course.create(institution, pianoT1, year2026, piano));
              final var audioCourse2026 =
                  persist(Course.create(institution, audioT1, year2026, null));
              final var t2Course2026 = persist(Course.create(institution, audioT2, year2026, null));
              final var armoniaCourse2025 =
                  persist(Course.create(institution, armoniaT1, year2025, null));

              // P1: turns 20 on reportDate, complete demographic data, 2 spaces in ONE application
              final var p1 =
                  personWithDemographics(
                      institution,
                      "44000101",
                      "Ana",
                      "Alvarez",
                      reportDate.minusYears(20),
                      PersonSex.FEMALE);
              final var appP1 =
                  application(
                      institution,
                      p1,
                      t1,
                      year2026,
                      period2026,
                      EnrollmentApplicationStatus.APPROVED);
              addEducation(appP1, false, EducationLevel.SECONDARY, true);
              addPreference(appP1, "Mañana", true);
              addCourse(institution, appP1, armoniaCourse2026);
              addCourse(institution, appP1, pianoCourse2026);

              // P2: turns 20 the day after reportDate (age 19), missing sex & shift -> No informado
              final var p2 =
                  personWithDemographics(
                      institution,
                      "44000102",
                      "Bruno",
                      "Benitez",
                      reportDate.minusYears(20).plusDays(1),
                      null);
              final var appP2 =
                  application(
                      institution,
                      p2,
                      t1,
                      year2026,
                      period2026,
                      EnrollmentApplicationStatus.APPROVED);
              addEducation(appP2, true, EducationLevel.SECONDARY, null);
              addPreference(appP2, null, false);
              addCourse(institution, appP2, audioCourse2026);

              // Outside status filter: 2026 / T1 / SUBMITTED
              final var p3 =
                  personWithDemographics(
                      institution,
                      "44000103",
                      "Carla",
                      "Castro",
                      reportDate.minusYears(22),
                      PersonSex.FEMALE);
              final var appP3 =
                  application(
                      institution,
                      p3,
                      t1,
                      year2026,
                      period2026,
                      EnrollmentApplicationStatus.SUBMITTED);
              addCourse(institution, appP3, audioCourse2026);

              // Outside training path filter: 2026 / T2 / APPROVED
              final var p4 =
                  personWithDemographics(
                      institution,
                      "44000104",
                      "Diego",
                      "Diaz",
                      reportDate.minusYears(25),
                      PersonSex.MALE);
              final var appP4 =
                  application(
                      institution,
                      p4,
                      t2,
                      year2026,
                      period2026,
                      EnrollmentApplicationStatus.APPROVED);
              addCourse(institution, appP4, t2Course2026);

              // Outside year filter: 2025 / T1 / APPROVED
              final var p5 =
                  personWithDemographics(
                      institution,
                      "44000105",
                      "Elena",
                      "Esteban",
                      reportDate.minusYears(24),
                      PersonSex.NON_BINARY);
              final var appP5 =
                  application(
                      institution,
                      p5,
                      t1,
                      year2025,
                      period2025,
                      EnrollmentApplicationStatus.APPROVED);
              addCourse(institution, appP5, armoniaCourse2025);

              em.flush();

              return new Fixture(
                  institution.getId(),
                  reader.getId(),
                  year2026.getId(),
                  year2025.getId(),
                  t1.getId(),
                  t2.getId(),
                  level1.getId(),
                  appP1.getId(),
                  appP2.getId());
            });
  }

  @AfterEach
  void clearPrincipal() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void
      filtersApplicationsComputesExactAgesMarksMissingDataAndGroupsMultipleSpacesWithoutDuplication() {
    grant(null);

    // Vary individual filters first
    assertThat(
            detailedReport
                .execute(f.institutionId(), f.year2026Id(), null, null, null)
                .totalApplications())
        .isEqualTo(4);
    assertThat(
            detailedReport
                .execute(f.institutionId(), null, f.t1Id(), null, null)
                .totalApplications())
        .isEqualTo(4);
    assertThat(
            detailedReport
                .execute(f.institutionId(), null, null, null, EnrollmentApplicationStatus.APPROVED)
                .totalApplications())
        .isEqualTo(4);

    // Combine year 2026 + T1 + APPROVED + level 1 -> exactly P1 and P2
    final var combined =
        detailedReport.execute(
            f.institutionId(),
            f.year2026Id(),
            f.t1Id(),
            f.level1Id(),
            EnrollmentApplicationStatus.APPROVED);

    assertThat(combined.totalApplications()).isEqualTo(2);
    assertThat(combined.applications())
        .extracting(
            r -> r.applicationId(),
            r -> r.applicantFullName(),
            r -> r.documentNumber(),
            r -> r.age(),
            r -> r.sexLabel(),
            r -> r.secondaryEducationStatus(),
            r -> r.shift(),
            r -> r.photoAndVoiceAuthorization())
        .containsExactly(
            tuple(
                f.appP1Id(),
                "Alvarez, Ana",
                "44000101",
                20,
                "Femenino",
                "Secundario completo",
                "Mañana",
                "Autoriza"),
            tuple(
                f.appP2Id(),
                "Benitez, Bruno",
                "44000102",
                19,
                "No informado",
                "Secundario en curso",
                "No informado",
                "No autoriza"));

    // Verify P1 has both spaces in a single row (no duplication) and nationality/level populated
    final var p1Row = combined.applications().getFirst();
    assertThat(p1Row.nationality()).isNotBlank().isNotEqualTo("No informado");
    assertThat(p1Row.levelNames()).containsExactly("Nivel 1");
    assertThat(p1Row.spaces())
        .extracting(s -> s.academicSpaceName(), s -> s.instrumentName())
        .containsExactly(tuple("Armonía", null), tuple("Instrumento I", "Piano"));
  }

  @Test
  void reportsEmptyResultsAndEnforcesAuthorizationScope() {
    grant(null);

    // Empty combination: 2026 / T1 / REJECTED
    final var empty =
        detailedReport.execute(
            f.institutionId(),
            f.year2026Id(),
            f.t1Id(),
            null,
            EnrollmentApplicationStatus.REJECTED);
    assertThat(empty.totalApplications()).isZero();
    assertThat(empty.applications()).isEmpty();

    // Unauthorized user U0 without ENROLLMENT_APPLICATION_READ
    final UUID u0PersonId =
        tx(
            () ->
                persist(
                        InstitutionalTestData.person(
                            em.getReference(Institution.class, f.institutionId()), "44009999"))
                    .getId());
    authenticate(u0PersonId);

    final var unauthorized =
        detailedReport.execute(f.institutionId(), f.year2026Id(), f.t1Id(), null, null);
    assertThat(unauthorized.totalApplications()).isZero();
    assertThat(unauthorized.applications()).isEmpty();

    // Training-path scoped user (only T2) sees only T2 and cannot see T1
    grant(f.t2Id());

    final var scopedAll =
        detailedReport.execute(f.institutionId(), f.year2026Id(), null, null, null);
    assertThat(scopedAll.totalApplications()).isEqualTo(1);
    assertThat(scopedAll.applications())
        .extracting(r -> r.trainingPathName(), r -> r.documentNumber())
        .containsExactly(tuple("CAV", "44000104"));

    final var scopedForbiddenPath =
        detailedReport.execute(f.institutionId(), f.year2026Id(), f.t1Id(), null, null);
    assertThat(scopedForbiddenPath.totalApplications()).isZero();
    assertThat(scopedForbiddenPath.applications()).isEmpty();
  }

  private Person personWithDemographics(
      final Institution institution,
      final String dni,
      final String firstName,
      final String lastName,
      final LocalDate birthDate,
      final @Nullable PersonSex sex) {
    final var person = InstitutionalTestData.person(institution, dni);
    person.updateIdentity(
        firstName, lastName, birthDate, person.getBirthCity(), person.getNationalityCountry());
    person.updateSex(sex);
    return persist(person);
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

  private EnrollmentPeriod period(
      final Institution institution, final AcademicYear year, final String name) {
    return persist(
        EnrollmentPeriod.builder()
            .institution(institution)
            .academicYear(year)
            .name(name)
            .startDate(Instant.parse(year.getYear() + "-02-01T00:00:00Z"))
            .endDate(Instant.parse(year.getYear() + "-03-31T23:59:59Z"))
            .status(EnrollmentPeriodStatus.OPEN)
            .scopeConfigured(false)
            .build());
  }

  private AcademicSpace space(
      final Institution institution, final String name, final boolean instrumental) {
    return persist(
        AcademicSpace.create(
            institution,
            name,
            null,
            AcademicSpaceType.SUBJECT,
            instrumental ? AcademicSpaceFormat.INDIVIDUAL : AcademicSpaceFormat.GRUPAL,
            instrumental));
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

  private EnrollmentApplication application(
      final Institution institution,
      final Person applicant,
      final TrainingPath path,
      final AcademicYear year,
      final EnrollmentPeriod period,
      final EnrollmentApplicationStatus status) {
    return persist(
        EnrollmentApplication.builder()
            .institution(institution)
            .applicantPerson(applicant)
            .trainingPathId(path.getId())
            .academicYear(year)
            .enrollmentPeriod(period)
            .status(status)
            .build());
  }

  private void addEducation(
      final EnrollmentApplication app,
      final Boolean currentlyStudying,
      final EducationLevel level,
      final @Nullable Boolean secondaryCompleted) {
    final var education = ApplicantEducationBackground.builder().enrollmentApplication(app).build();
    education.updateSchooling(
        currentlyStudying, level, "Escuela", null, null, secondaryCompleted, null);
    persist(education);
  }

  private void addPreference(
      final EnrollmentApplication app,
      final @Nullable String preferredShift,
      final boolean allowsImageUse) {
    final var builder =
        ApplicantPreference.builder().enrollmentApplication(app).allowsImageUse(allowsImageUse);
    if (preferredShift != null) {
      builder.preferredShift(preferredShift);
    }
    persist(builder.build());
  }

  private void addCourse(
      final Institution institution, final EnrollmentApplication app, final Course course) {
    persist(EnrollmentApplicationCourse.create(institution, app, course, null));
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
                                em.getReference(Institution.class, f.institutionId()), "44008888"))
                        .getId());
    tx(
        () -> {
          jdbcTemplate.update(
              "INSERT INTO roles (role_id, code, name, scope, is_system, institution_id, created_at, updated_at) VALUES (?, ?, ?, 'INSTITUTION', false, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              role,
              "ENR_REP_" + role,
              "Reportes Inscripciones " + role,
              f.institutionId());
          jdbcTemplate.update(
              "INSERT INTO role_permissions (role_id, permission_id) SELECT ?, permission_id FROM permissions WHERE code = ?",
              role,
              PermissionCode.ENROLLMENT_APPLICATION_READ.getCode());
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
      UUID t1Id,
      UUID t2Id,
      UUID level1Id,
      UUID appP1Id,
      UUID appP2Id) {}
}
