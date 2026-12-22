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
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentSource;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetTeacherActivityDetailUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetTeacherActivityReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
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
class TeacherActivityReportPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired GetTeacherActivityReportUseCase summaryReport;
  @Autowired GetTeacherActivityDetailUseCase detailReport;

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
                  InstitutionalTestData.createInstitution(em, "teacher-rep-" + UUID.randomUUID());
              final var reader = persist(InstitutionalTestData.person(institution, "42000001"));

              final var year2026 = year(institution, 2026);
              final var year2025 = year(institution, 2025);

              final var profesorado =
                  persist(TrainingPath.create(institution, "Profesorado", null));
              final var planProf = activePlan(institution, profesorado, "Plan Profesorado");
              final var levelProf = persist(AcademicLevel.create(planProf, "Nivel 1", 1, null));

              final var cav = persist(TrainingPath.create(institution, "CAV", null));
              final var planCav = activePlan(institution, cav, "Plan CAV");
              final var levelCav = persist(AcademicLevel.create(planCav, "Nivel 1", 1, null));

              final var spaceArmonia = space(institution, "Armonía");
              final var spaceAudio = space(institution, "Audioperceptiva");
              final var spaceCoro = space(institution, "Coro");

              final var armoniaProf = placement(institution, planProf, spaceArmonia, levelProf, 1);
              final var audioCav = placement(institution, planCav, spaceAudio, levelCav, 1);
              final var coroProf = placement(institution, planProf, spaceCoro, levelProf, 2);

              final var d1 = persist(InstitutionalTestData.person(institution, "42000101"));
              final var d2 = persist(InstitutionalTestData.person(institution, "42000102"));
              final var d0 = persist(InstitutionalTestData.person(institution, "42000100"));

              final var e1 = student(institution, "42000201");
              final var e2 = student(institution, "42000202");
              final var e3 = student(institution, "42000203");
              final var e4 = student(institution, "42000204");
              final var eWithdrawn = student(institution, "42000205");

              // 2026: CL1 (Profesorado / Armonía) shared by D1 and D2 -> students E1, E2
              final var cl1 = courseClass(armoniaProf, year2026, 1);
              assignTeacher(cl1, d1);
              assignTeacher(cl1, d2);
              addSchedule(cl1, CourseDay.MONDAY, LocalTime.of(14, 0), LocalTime.of(16, 0));
              enroll(e1, cl1);
              enroll(e2, cl1);
              // Withdrawn student must be excluded from active/completed activity counts
              enroll(eWithdrawn, cl1)
                  .withdraw(CourseEnrollmentStatus.WITHDRAWN, Instant.now(), null, "Baja");

              // 2026: CL2 (CAV / Audioperceptiva) taught by D1 -> students E1, E3
              final var cl2 = courseClass(audioCav, year2026, 1);
              assignTeacher(cl2, d1);
              addSchedule(cl2, CourseDay.WEDNESDAY, LocalTime.of(18, 0), LocalTime.of(20, 0));
              enroll(e1, cl2);
              enroll(e3, cl2);

              // 2026: CL0 (Profesorado / Coro) taught by D0 -> zero students (CP-CSMFB-200-02)
              final var cl0 = courseClass(coroProf, year2026, 1);
              assignTeacher(cl0, d0);
              addSchedule(cl0, CourseDay.FRIDAY, LocalTime.of(17, 0), LocalTime.of(19, 0));

              // 2025: CL3 (Profesorado / Armonía) taught by D1 -> student E4 (completed)
              final var cl3 = courseClass(armoniaProf, year2025, 1);
              assignTeacher(cl3, d1);
              addSchedule(cl3, CourseDay.TUESDAY, LocalTime.of(15, 0), LocalTime.of(17, 0));
              enroll(e4, cl3)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PASSED,
                      Instant.parse("2025-12-01T12:00:00Z"),
                      "Aprobado 2025");

              em.flush();

              return new Fixture(
                  institution.getId(),
                  reader.getId(),
                  year2026.getId(),
                  year2025.getId(),
                  profesorado.getId(),
                  cav.getId(),
                  d1.getId(),
                  d2.getId(),
                  d0.getId(),
                  cl1.getId(),
                  cl2.getId(),
                  cl3.getId(),
                  e1.getId(),
                  e2.getId(),
                  e3.getId(),
                  e4.getId());
            });
  }

  @AfterEach
  void clearPrincipal() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void reportsUniqueStudentsPerTeacherSharedClassesSchedulesAndYearPathFilters() {
    grant(null);

    // 2026 general report: D1 (3 unique), D2 (2 unique via shared CL1), D0 (0)
    final var report2026 = summaryReport.execute(f.institutionId(), f.year2026Id(), null);
    assertThat(report2026.academicYear()).isEqualTo(2026);
    assertThat(report2026.teacherCount()).isEqualTo(3);
    assertThat(report2026.totalClasses()).isEqualTo(3);
    assertThat(report2026.teachers())
        .extracting(
            t -> t.teacherId(),
            t -> t.classCount(),
            t -> t.uniqueStudentCount(),
            t -> t.trainingPathNames())
        .containsExactly(
            tuple(f.d1Id(), 2, 3, List.of("CAV", "Profesorado")),
            tuple(f.d2Id(), 1, 2, List.of("Profesorado")),
            tuple(f.d0Id(), 1, 0, List.of("Profesorado")));

    // Detail for D1 in 2026: CL1 (E1, E2, shared with D2) & CL2 (E1, E3) -> unique = 3 (no E4)
    final var d1Detail2026 =
        detailReport.execute(f.institutionId(), f.d1Id(), f.year2026Id(), null);
    assertThat(d1Detail2026.uniqueStudentCount()).isEqualTo(3);
    assertThat(d1Detail2026.classCount()).isEqualTo(2);
    assertThat(d1Detail2026.classes())
        .extracting(c -> c.courseClassId(), c -> c.studentCount())
        .containsExactlyInAnyOrder(tuple(f.cl1Id(), 2), tuple(f.cl2Id(), 2));

    final var d1Cl1 =
        d1Detail2026.classes().stream()
            .filter(c -> c.courseClassId().equals(f.cl1Id()))
            .findFirst()
            .orElseThrow();
    assertThat(d1Cl1.students())
        .extracting(s -> s.studentId())
        .containsExactlyInAnyOrder(f.e1Id(), f.e2Id());
    assertThat(d1Cl1.sharedTeacherNames()).hasSize(1);
    assertThat(d1Cl1.schedules())
        .extracting(s -> s.dayOfWeek(), s -> s.startTime(), s -> s.endTime())
        .containsExactly(tuple(CourseDay.MONDAY, LocalTime.of(14, 0), LocalTime.of(16, 0)));

    final var d1Cl2 =
        d1Detail2026.classes().stream()
            .filter(c -> c.courseClassId().equals(f.cl2Id()))
            .findFirst()
            .orElseThrow();
    assertThat(d1Cl2.students())
        .extracting(s -> s.studentId())
        .containsExactlyInAnyOrder(f.e1Id(), f.e3Id());

    // Detail for D2 in 2026: includes E1 and E2 from shared class CL1
    final var d2Detail2026 =
        detailReport.execute(f.institutionId(), f.d2Id(), f.year2026Id(), null);
    assertThat(d2Detail2026.uniqueStudentCount()).isEqualTo(2);
    assertThat(d2Detail2026.classes()).hasSize(1);
    assertThat(d2Detail2026.classes().getFirst().students())
        .extracting(s -> s.studentId())
        .containsExactlyInAnyOrder(f.e1Id(), f.e2Id());
    assertThat(d2Detail2026.classes().getFirst().sharedTeacherNames()).hasSize(1);

    // Filter 2026 by CAV training path: only D1 with CL2 (E1, E3 -> 2 unique)
    final var report2026Cav = summaryReport.execute(f.institutionId(), f.year2026Id(), f.cavId());
    assertThat(report2026Cav.teachers())
        .extracting(t -> t.teacherId(), t -> t.classCount(), t -> t.uniqueStudentCount())
        .containsExactly(tuple(f.d1Id(), 1, 2));

    // Switch to 2025: only D1 with CL3 and E4 (total = 1)
    final var report2025 = summaryReport.execute(f.institutionId(), f.year2025Id(), null);
    assertThat(report2025.teachers())
        .extracting(t -> t.teacherId(), t -> t.uniqueStudentCount())
        .containsExactly(tuple(f.d1Id(), 1));

    final var d1Detail2025 =
        detailReport.execute(f.institutionId(), f.d1Id(), f.year2025Id(), null);
    assertThat(d1Detail2025.uniqueStudentCount()).isEqualTo(1);
    assertThat(d1Detail2025.classes())
        .extracting(c -> c.courseClassId(), c -> c.studentCount())
        .containsExactly(tuple(f.cl3Id(), 1));
    assertThat(d1Detail2025.classes().getFirst().students())
        .extracting(s -> s.studentId())
        .containsExactly(f.e4Id());
  }

  @Test
  void showsZeroForTeacherWithEmptyClassAndEnforcesAuthorizationScope() {
    grant(null);

    // D0 has empty class CL0 in 2026 -> summary shows 0, detail shows class with empty list
    final var d0Detail = detailReport.execute(f.institutionId(), f.d0Id(), f.year2026Id(), null);
    assertThat(d0Detail.uniqueStudentCount()).isZero();
    assertThat(d0Detail.classCount()).isEqualTo(1);
    assertThat(d0Detail.classes()).hasSize(1);
    assertThat(d0Detail.classes().getFirst().studentCount()).isZero();
    assertThat(d0Detail.classes().getFirst().students()).isEmpty();

    // Unauthorized user U0 without COURSE_ENROLLMENT_READ
    final UUID u0PersonId =
        tx(
            () ->
                persist(
                        InstitutionalTestData.person(
                            em.getReference(Institution.class, f.institutionId()), "42009999"))
                    .getId());
    authenticate(u0PersonId);

    final var unauthorizedSummary = summaryReport.execute(f.institutionId(), f.year2026Id(), null);
    assertThat(unauthorizedSummary.teachers()).isEmpty();

    assertThatThrownBy(
            () -> detailReport.execute(f.institutionId(), f.d1Id(), f.year2026Id(), null))
        .isInstanceOf(ScopedResourceNotFoundException.class);

    // Training-path scoped user (CAV only) sees only CAV classes and cannot query Profesorado
    grant(f.cavId());

    final var scopedSummary = summaryReport.execute(f.institutionId(), f.year2026Id(), null);
    assertThat(scopedSummary.teachers())
        .extracting(t -> t.teacherId(), t -> t.trainingPathNames())
        .containsExactly(tuple(f.d1Id(), List.of("CAV")));

    assertThatThrownBy(
            () ->
                detailReport.execute(
                    f.institutionId(), f.d1Id(), f.year2026Id(), f.profesoradoId()))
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

  private void assignTeacher(final CourseClass courseClass, final Person teacher) {
    persist(CourseClassTeacher.create(courseClass.getInstitution(), courseClass, teacher));
  }

  private void addSchedule(
      final CourseClass courseClass,
      final CourseDay dayOfWeek,
      final LocalTime start,
      final LocalTime end) {
    final var day =
        persist(
            CourseClassDay.create(courseClass.getInstitution(), courseClass, dayOfWeek, 20, null));
    persist(CourseClassSchedule.create(courseClass.getInstitution(), day, start, end));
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
                                em.getReference(Institution.class, f.institutionId()), "42008888"))
                        .getId());
    tx(
        () -> {
          jdbcTemplate.update(
              "INSERT INTO roles (role_id, code, name, scope, is_system, institution_id, created_at, updated_at) VALUES (?, ?, ?, 'INSTITUTION', false, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              role,
              "TEACHER_REP_" + role,
              "Reportes Docente " + role,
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
      UUID d1Id,
      UUID d2Id,
      UUID d0Id,
      UUID cl1Id,
      UUID cl2Id,
      UUID cl3Id,
      UUID e1Id,
      UUID e2Id,
      UUID e3Id,
      UUID e4Id) {}
}
