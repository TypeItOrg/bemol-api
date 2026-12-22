package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicLevel;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassTeacher;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Instrument;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.InstrumentIcon;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollmentSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseIndividualSlot;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentSource;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstrumentAvailabilityDetailUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstrumentAvailabilityReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData;
import ar.edu.utn.frvm.typeit.bemol_api.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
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
class InstrumentAvailabilityReportPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired GetInstrumentAvailabilityReportUseCase summaryReport;
  @Autowired GetInstrumentAvailabilityDetailUseCase detailReport;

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
                  InstitutionalTestData.createInstitution(em, "inst-rep-" + UUID.randomUUID());
              final var reader = persist(InstitutionalTestData.person(institution, "43000001"));
              final var teacher1 = persist(InstitutionalTestData.person(institution, "43000011"));
              final var teacher2 = persist(InstitutionalTestData.person(institution, "43000012"));

              final var year2026 = year(institution, 2026);
              final var year2025 = year(institution, 2025);

              final var t1 = persist(TrainingPath.create(institution, "Profesorado", null));
              final var planT1 = activePlan(institution, t1, "Plan Profesorado");
              final var levelT1 = persist(AcademicLevel.create(planT1, "Nivel 1", 1, null));

              final var t2 = persist(TrainingPath.create(institution, "CAV", null));
              final var planT2 = activePlan(institution, t2, "Plan CAV");
              final var levelT2 = persist(AcademicLevel.create(planT2, "Nivel 1", 1, null));

              final var piano =
                  persist(Instrument.create(institution, "Piano", null, InstrumentIcon.PIANO));
              final var violin =
                  persist(Instrument.create(institution, "Violín", null, InstrumentIcon.MUSIC));
              final var flauta =
                  persist(Instrument.create(institution, "Flauta", null, InstrumentIcon.MUSIC));

              final var spaceInst =
                  space(institution, "Instrumento I", AcademicSpaceFormat.INDIVIDUAL);
              final var spaceRep = space(institution, "Repertorio", AcademicSpaceFormat.GRUPAL);

              final var instT1 = placement(institution, planT1, spaceInst, levelT1, 1);
              final var repT1 = placement(institution, planT1, spaceRep, levelT1, 2);
              final var instT2 = placement(institution, planT2, spaceInst, levelT2, 1);

              final var e1 = student(institution, "43000101");
              final var e2 = student(institution, "43000102");
              final var e3Person = persist(InstitutionalTestData.person(institution, "43000103"));
              final var e4Person = persist(InstitutionalTestData.person(institution, "43000104"));
              final var e5 = student(institution, "43000105");
              final var e6 = student(institution, "43000106");

              // 2026 / T1 / Piano - Individual class (3 slots: 2 occupied by E1 & E2, 1 vacant)
              final var pianoClass1 = courseClass(instT1, year2026, piano, 1);
              persist(CourseClassTeacher.create(institution, pianoClass1, teacher1));
              final var monDay =
                  persist(
                      CourseClassDay.create(institution, pianoClass1, CourseDay.MONDAY, null, 60));
              final var monSchedule =
                  persist(
                      CourseClassSchedule.create(
                          institution, monDay, LocalTime.of(14, 0), LocalTime.of(16, 0)));
              final var monSlot1 =
                  persist(
                      CourseIndividualSlot.create(
                          institution, monSchedule, LocalTime.of(14, 0), LocalTime.of(15, 0)));
              final var monSlot2 =
                  persist(
                      CourseIndividualSlot.create(
                          institution, monSchedule, LocalTime.of(15, 0), LocalTime.of(16, 0)));
              final var tueDay =
                  persist(
                      CourseClassDay.create(institution, pianoClass1, CourseDay.TUESDAY, null, 60));
              final var tueSchedule =
                  persist(
                      CourseClassSchedule.create(
                          institution, tueDay, LocalTime.of(14, 0), LocalTime.of(15, 0)));
              persist(
                  CourseIndividualSlot.create(
                      institution, tueSchedule, LocalTime.of(14, 0), LocalTime.of(15, 0)));

              final var e1Piano1 = enroll(e1, pianoClass1);
              final var e2Piano1 = enroll(e2, pianoClass1);
              persist(
                  CourseEnrollmentSchedule.create(
                      institution,
                      e1Piano1,
                      monSchedule,
                      monSlot1,
                      CourseDay.MONDAY,
                      monSlot1.getStartTime(),
                      monSlot1.getEndTime()));
              persist(
                  CourseEnrollmentSchedule.create(
                      institution,
                      e2Piano1,
                      monSchedule,
                      monSlot2,
                      CourseDay.MONDAY,
                      monSlot2.getStartTime(),
                      monSlot2.getEndTime()));

              // 2026 / T1 / Piano - Group class (2nd enrollment for E1, must NOT duplicate E1)
              final var pianoClass2 = courseClass(repT1, year2026, piano, 1);
              persist(CourseClassTeacher.create(institution, pianoClass2, teacher2));
              final var wedDay =
                  persist(
                      CourseClassDay.create(
                          institution, pianoClass2, CourseDay.WEDNESDAY, 10, null));
              final var wedSchedule =
                  persist(
                      CourseClassSchedule.create(
                          institution, wedDay, LocalTime.of(18, 0), LocalTime.of(20, 0)));
              final var e1Piano2 = enroll(e1, pianoClass2);
              persist(
                  CourseEnrollmentSchedule.create(
                      institution,
                      e1Piano2,
                      wedSchedule,
                      null,
                      CourseDay.WEDNESDAY,
                      wedSchedule.getStartTime(),
                      wedSchedule.getEndTime()));

              // E3 rejected application & E4 cancelled application (no effective enrollment)
              persist(
                  EnrollmentApplication.builder()
                      .institution(institution)
                      .applicantPerson(e3Person)
                      .trainingPathId(t1.getId())
                      .academicYear(year2026)
                      .status(EnrollmentApplicationStatus.REJECTED)
                      .rejectionReason("Rechazada")
                      .build());
              persist(
                  EnrollmentApplication.builder()
                      .institution(institution)
                      .applicantPerson(e4Person)
                      .trainingPathId(t1.getId())
                      .academicYear(year2026)
                      .status(EnrollmentApplicationStatus.CANCELLED)
                      .build());

              // E5: Piano in 2026/T2 (CAV) and 2025/T1 (Profesorado)
              enroll(e5, courseClass(instT2, year2026, piano, 1));
              enroll(e5, courseClass(instT1, year2025, piano, 1));

              // E6: Violín in 2026/T1
              final var violinClass = courseClass(instT1, year2026, violin, 1);
              persist(CourseClassTeacher.create(institution, violinClass, teacher1));
              enroll(e6, violinClass);

              em.flush();

              return new Fixture(
                  institution.getId(),
                  reader.getId(),
                  year2026.getId(),
                  year2025.getId(),
                  t1.getId(),
                  t2.getId(),
                  piano.getId(),
                  violin.getId(),
                  flauta.getId(),
                  e1.getId(),
                  e2.getId(),
                  e5.getId(),
                  e6.getId());
            });
  }

  @AfterEach
  void clearPrincipal() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void countsUniqueEffectiveStudentsShowsAvailabilityAndRecalculatesAcrossFilters() {
    grant(null);

    // 2026 / T1: Piano = 2 unique (E1, E2), Violín = 1 (E6), Flauta = 0; E3, E4, E5 excluded
    final var report2026T1 =
        summaryReport.execute(f.institutionId(), f.year2026Id(), f.t1Id(), null);

    assertThat(report2026T1.academicYear()).isEqualTo(2026);
    assertThat(report2026T1.totalUniqueStudents()).isEqualTo(3);
    assertThat(report2026T1.instruments())
        .extracting(
            i -> i.instrumentName(),
            i -> i.uniqueStudentCount(),
            i -> i.totalCapacity(),
            i -> i.occupiedCapacity(),
            i -> i.remainingCapacity())
        .containsExactly(
            tuple("Piano", 2, 13, 3, 10),
            tuple("Violín", 1, null, 0, null),
            tuple("Flauta", 0, null, 0, null));

    // Detail for Piano in 2026/T1: teachers, occupied & vacant slots, capacities, E1 & E2 only
    final var pianoDetail =
        detailReport.execute(f.institutionId(), f.pianoId(), f.year2026Id(), f.t1Id());

    assertThat(pianoDetail.uniqueStudentCount()).isEqualTo(2);
    assertThat(pianoDetail.classCount()).isEqualTo(2);
    assertThat(pianoDetail.totalCapacity()).isEqualTo(13);
    assertThat(pianoDetail.occupiedCapacity()).isEqualTo(3);
    assertThat(pianoDetail.remainingCapacity()).isEqualTo(10);

    final var individualClass =
        pianoDetail.classes().stream()
            .filter(c -> c.format() == AcademicSpaceFormat.INDIVIDUAL)
            .findFirst()
            .orElseThrow();
    assertThat(individualClass.teacherNames()).hasSize(1);
    assertThat(individualClass.studentCount()).isEqualTo(2);
    assertThat(individualClass.students())
        .extracting(s -> s.studentId())
        .containsExactlyInAnyOrder(f.e1Id(), f.e2Id());
    assertThat(individualClass.slots())
        .extracting(s -> s.dayOfWeek(), s -> s.startTime(), s -> s.occupied())
        .containsExactly(
            tuple(CourseDay.MONDAY, LocalTime.of(14, 0), true),
            tuple(CourseDay.MONDAY, LocalTime.of(15, 0), true),
            tuple(CourseDay.TUESDAY, LocalTime.of(14, 0), false));

    // Switch to 2026 / T2 (CAV): only E5 in Piano; Violín = 0
    final var report2026T2 =
        summaryReport.execute(f.institutionId(), f.year2026Id(), f.t2Id(), null);
    assertThat(report2026T2.instruments())
        .extracting(i -> i.instrumentName(), i -> i.uniqueStudentCount())
        .containsExactly(tuple("Piano", 1), tuple("Flauta", 0), tuple("Violín", 0));

    // Switch to 2025 / T1: only E5 in Piano
    final var pianoDetail2025 =
        detailReport.execute(f.institutionId(), f.pianoId(), f.year2025Id(), f.t1Id());
    assertThat(pianoDetail2025.uniqueStudentCount()).isEqualTo(1);
    assertThat(pianoDetail2025.classes().getFirst().students())
        .extracting(s -> s.studentId())
        .containsExactly(f.e5Id());
  }

  @Test
  void showsZeroForInstrumentWithoutStudentsAndEnforcesAuthorizationScope() {
    grant(null);

    // Flauta detail in 2026/T1 -> 0 students, no classes
    final var flautaDetail =
        detailReport.execute(f.institutionId(), f.flautaId(), f.year2026Id(), f.t1Id());
    assertThat(flautaDetail.instrumentName()).isEqualTo("Flauta");
    assertThat(flautaDetail.uniqueStudentCount()).isZero();
    assertThat(flautaDetail.classes()).isEmpty();

    // Unauthorized user U0 without COURSE_ENROLLMENT_READ
    final UUID u0PersonId =
        tx(
            () ->
                persist(
                        InstitutionalTestData.person(
                            em.getReference(Institution.class, f.institutionId()), "43009999"))
                    .getId());
    authenticate(u0PersonId);

    final var unauthorizedSummary =
        summaryReport.execute(f.institutionId(), f.year2026Id(), f.t1Id(), null);
    assertThat(unauthorizedSummary.instruments()).isEmpty();

    assertThatThrownBy(
            () -> detailReport.execute(f.institutionId(), f.pianoId(), f.year2026Id(), f.t1Id()))
        .isInstanceOf(ScopedResourceNotFoundException.class);

    // Training-path scoped user (only T2 / CAV) cannot query T1 / Profesorado
    grant(f.t2Id());

    final var scopedSummary = summaryReport.execute(f.institutionId(), f.year2026Id(), null, null);
    assertThat(scopedSummary.instruments())
        .extracting(i -> i.instrumentName(), i -> i.uniqueStudentCount())
        .containsExactly(tuple("Piano", 1), tuple("Flauta", 0), tuple("Violín", 0));

    assertThatThrownBy(
            () -> detailReport.execute(f.institutionId(), f.pianoId(), f.year2026Id(), f.t1Id()))
        .isInstanceOf(ScopedResourceNotFoundException.class);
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

  private AcademicSpace space(
      final Institution institution, final String name, final AcademicSpaceFormat format) {
    return persist(
        AcademicSpace.create(institution, name, null, AcademicSpaceType.SUBJECT, format, true));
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
      final StudyPlanSpace placement,
      final AcademicYear year,
      final Instrument instrument,
      final int classNumber) {
    final var course =
        persist(Course.create(placement.getInstitution(), placement, year, instrument));
    return persist(CourseClass.create(placement.getInstitution(), course, classNumber));
  }

  private Student student(final Institution institution, final String document) {
    return persist(
        Student.builder()
            .institution(institution)
            .person(persist(InstitutionalTestData.person(institution, document)))
            .fileNumber("LEG-" + document)
            .enrollmentDate(LocalDate.of(2025, 1, 1))
            .build());
  }

  private CourseEnrollment enroll(final Student student, final CourseClass courseClass) {
    return persist(
        CourseEnrollment.create(
            courseClass.getInstitution(),
            student,
            courseClass.getCourse(),
            courseClass,
            CourseEnrollmentSource.MANUAL,
            null,
            Instant.now()));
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
                                em.getReference(Institution.class, f.institutionId()), "43008888"))
                        .getId());
    tx(
        () -> {
          jdbcTemplate.update(
              "INSERT INTO roles (role_id, code, name, scope, is_system, institution_id, created_at, updated_at) VALUES (?, ?, ?, 'INSTITUTION', false, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              role,
              "INST_REP_" + role,
              "Reportes Instrumento " + role,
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
      UUID t1Id,
      UUID t2Id,
      UUID pianoId,
      UUID violinId,
      UUID flautaId,
      UUID e1Id,
      UUID e2Id,
      UUID e5Id,
      UUID e6Id) {}
}
