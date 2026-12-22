package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassTeacher;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Instrument;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.InstrumentIcon;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentSource;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData;
import ar.edu.utn.frvm.typeit.bemol_api.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.assertj.core.groups.Tuple;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class InstitutionalAcademicReportPostgresIntegrationTest extends DatabaseMigrationTestSupport {
  private static final int YEAR = 2026;

  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired GetInstitutionalAcademicReportUseCase report;
  @Autowired CourseEnrollmentService enrollments;

  private Fixture f = new Fixture(new UUID(0, 0), new UUID(0, 0), new UUID(0, 0), new UUID(0, 0));

  @BeforeEach
  void enrollStudentsInTwoTrainingPaths() {
    f =
        tx(
            () -> {
              final var institution =
                  InstitutionalTestData.createInstitution(em, "report-" + UUID.randomUUID());
              final var reader = persist(InstitutionalTestData.person(institution, "00020001"));
              final var teacher = persist(InstitutionalTestData.person(institution, "00020002"));
              final var otherTeacher =
                  persist(InstitutionalTestData.person(institution, "00020003"));
              final var plan = plan(institution, "Profesorado");
              final var otherPlan = plan(institution, "Tecnicatura");
              final var year = year(institution, YEAR);
              final var first = student(institution, "00020011");
              final var second = student(institution, "00020012");
              final var third = student(institution, "00020013");

              final var guitar = courseClass(plan, year, "Guitarra", 1, teacher);
              enroll(first, guitar);
              enroll(second, guitar)
                  .recordAcademicResult(AcademicEnrollmentStatus.PASSED, Instant.now(), "Aprobado");
              enroll(first, courseClass(plan, year, "Piano", 2, teacher))
                  .withdraw(CourseEnrollmentStatus.WITHDRAWN, Instant.now(), null, "Baja");
              enroll(third, courseClass(otherPlan, year, "Violín", 1, otherTeacher));

              // Two cycles ago is part of the history; seven cycles ago is not.
              enroll(first, courseClass(plan, year(institution, YEAR - 2), "Coro", 3, teacher));
              enroll(first, courseClass(plan, year(institution, YEAR - 7), "Canto", 4, teacher));
              em.flush();

              return new Fixture(
                  institution.getId(),
                  reader.getId(),
                  year.getId(),
                  requireNonNull(plan.getTrainingPath()).getId());
            });
  }

  @AfterEach
  void clearPrincipal() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void summarizesTheWholeInstitution() {
    grant(null);

    final var result = report.execute(f.institutionId(), f.yearId());

    assertThat(result.cycle()).isEqualTo(new AcademicCycleActivityResponse(YEAR, 3, 2, 2, 1, 1, 1));
    assertThat(result.history())
        .extracting(activity -> activity.year())
        .containsExactly(YEAR - 2, YEAR);
    assertThat(result.teachers()).extracting(item -> item.count()).containsExactly(2L, 1L);
    assertThat(result.approvedSpaces())
        .extracting(item -> item.name(), item -> item.count())
        .containsExactly(tuple("Guitarra", 1L));
    assertThat(instruments())
        .containsExactly(
            tuple("Guitarra", InstrumentIcon.PIANO, 1L, 2L),
            tuple("Piano", InstrumentIcon.PIANO, 0L, 0L),
            tuple("Violín", InstrumentIcon.PIANO, 1L, 1L));
  }

  @Test
  void limitsEveryFigureToTheAllowedTrainingPath() {
    grant(f.pathId());

    final var result = report.execute(f.institutionId(), f.yearId());

    assertThat(result.cycle()).isEqualTo(new AcademicCycleActivityResponse(YEAR, 2, 1, 1, 1, 1, 1));
    assertThat(result.teachers()).extracting(item -> item.count()).containsExactly(2L);
    assertThat(instruments())
        .containsExactly(
            tuple("Guitarra", InstrumentIcon.PIANO, 1L, 2L),
            tuple("Piano", InstrumentIcon.PIANO, 0L, 0L));
  }

  @Test
  void countsEachApprovedStudentOncePerSpaceOfAPlan() {
    grant(null);
    tx(
        () -> {
          final var institution = em.getReference(Institution.class, f.institutionId());
          final var year = em.getReference(AcademicYear.class, f.yearId());
          final var teacher = persist(InstitutionalTestData.person(institution, "00020004"));
          final var plan = plan(institution, "Ciclo básico");
          final var otherPlan = plan(institution, "Ciclo avanzado");
          final var choir = space(institution, "Conjunto");
          final var choirInPlan = placement(plan, choir, 1);
          final var piano = instrument(institution, "Oboe");
          final var first = courseClass(choirInPlan, year, piano, teacher);
          final var second =
              courseClass(choirInPlan, year, instrument(institution, "Arpa"), teacher);
          final var other = courseClass(placement(otherPlan, choir, 1), year, piano, teacher);
          final var ana = student(institution, "00020021");
          final var bruno = student(institution, "00020022");

          finish(ana, first, AcademicEnrollmentStatus.PASSED);
          finish(ana, second, AcademicEnrollmentStatus.PROMOTED);
          finish(bruno, first, AcademicEnrollmentStatus.PROMOTED);
          finish(student(institution, "00020023"), first, AcademicEnrollmentStatus.REGULARIZED);
          finish(student(institution, "00020024"), first, AcademicEnrollmentStatus.FAILED);
          finish(ana, other, AcademicEnrollmentStatus.PASSED);
          em.flush();
          return plan;
        });

    final var result = report.execute(f.institutionId(), f.yearId());

    assertThat(result.approvedSpaces())
        .extracting(item -> item.name(), item -> item.trainingPathName(), item -> item.count())
        .containsExactly(
            tuple("Conjunto", "Ciclo básico", 2L),
            tuple("Conjunto", "Ciclo avanzado", 1L),
            tuple("Guitarra", "Profesorado", 1L));
    assertThat(result.cycle().approvals()).isEqualTo(4);
  }

  @Test
  void keepsTeachersWithoutStudentsAndSkipsWithdrawals() {
    grant(null);
    final List<UUID> teachers =
        tx(
            () -> {
              final var institution = em.getReference(Institution.class, f.institutionId());
              final var year = em.getReference(AcademicYear.class, f.yearId());
              final var plan = plan(institution, "Ciclo básico");
              final var withdrawnOnly =
                  persist(InstitutionalTestData.person(institution, "00020005"));
              final var withoutStudents =
                  persist(InstitutionalTestData.person(institution, "00020006"));
              final var shared = courseClass(plan, year, "Oboe", 1, withdrawnOnly);

              enroll(student(institution, "00020025"), shared)
                  .withdraw(
                      CourseEnrollmentStatus.ADMINISTRATIVELY_WITHDRAWN,
                      Instant.now(),
                      null,
                      "Baja");
              courseClass(plan, year, "Arpa", 2, withoutStudents);
              em.flush();
              return List.of(withdrawnOnly.getId(), withoutStudents.getId());
            });

    final var result = report.execute(f.institutionId(), f.yearId());

    assertThat(result.teachers())
        .extracting(item -> item.id(), item -> item.count())
        .contains(tuple(teachers.get(0), 0L), tuple(teachers.get(1), 0L));
    assertThat(result.cycle().students()).isEqualTo(3);
    assertThat(result.cycle().withdrawn()).isEqualTo(2);
  }

  @Test
  void showsNothingWithoutPermission() {
    authenticate();

    final var result = report.execute(f.institutionId(), f.yearId());

    assertThat(result.cycle()).isEqualTo(AcademicCycleActivityResponse.empty(YEAR));
    assertThat(result.history()).isEmpty();
    assertThat(result.teachers()).isEmpty();
    assertThat(result.approvedSpaces()).isEmpty();
    assertThat(instruments()).isEmpty();
  }

  @Test
  void listsTheEnrollmentsOfAnInstrument() {
    grant(null);
    final UUID guitar =
        enrollments.countStudentsByInstrument(f.institutionId(), f.yearId()).stream()
            .filter(count -> "Guitarra".equals(count.instrumentName()))
            .map(item -> item.instrumentId())
            .findFirst()
            .orElseThrow();
    final var page = PageRequest.of(0, 20);

    assertThat(
            enrollments
                .listInstitutional(f.institutionId(), null, null, f.yearId(), guitar, page)
                .totalItems())
        .isEqualTo(2);
    assertThat(
            enrollments
                .listInstitutional(
                    f.institutionId(),
                    CourseEnrollmentStatus.ENROLLED,
                    null,
                    f.yearId(),
                    guitar,
                    page)
                .totalItems())
        .isEqualTo(1);
    assertThat(
            enrollments
                .listInstitutional(f.institutionId(), null, null, null, null, page)
                .totalItems())
        .isEqualTo(6);
  }

  @Test
  void rejectsACycleFromAnotherInstitution() {
    grant(null);

    assertThatThrownBy(() -> report.execute(fixtures.firstInstitutionId(), f.yearId()))
        .isInstanceOf(AcademicYearNotFoundException.class);
  }

  private List<Tuple> instruments() {
    return enrollments.countStudentsByInstrument(f.institutionId(), f.yearId()).stream()
        .map(
            count ->
                tuple(
                    count.instrumentName(),
                    count.instrumentIcon(),
                    count.enrolledStudents(),
                    count.totalStudents()))
        .toList();
  }

  private StudyPlan plan(final Institution institution, final String name) {
    final var path = persist(TrainingPath.create(institution, name, null));
    final var plan =
        persist(
            StudyPlan.create(institution, path, "Plan " + name, LocalDate.of(2019, 1, 1), null));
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

  private Student student(final Institution institution, final String document) {
    return persist(
        Student.builder()
            .institution(institution)
            .person(persist(InstitutionalTestData.person(institution, document)))
            .fileNumber(document)
            .enrollmentDate(LocalDate.of(YEAR, 1, 1))
            .build());
  }

  private CourseClass courseClass(
      final StudyPlan plan,
      final AcademicYear year,
      final String name,
      final int order,
      final Person teacher) {
    final var institution = plan.getInstitution();
    final var instrument = instrument(institution, name);
    return courseClass(placement(plan, space(institution, name), order), year, instrument, teacher);
  }

  private Instrument instrument(final Institution institution, final String name) {
    return persist(Instrument.create(institution, name, null, InstrumentIcon.PIANO));
  }

  private AcademicSpace space(final Institution institution, final String name) {
    return persist(
        AcademicSpace.create(
            institution,
            name,
            null,
            AcademicSpaceType.SUBJECT,
            AcademicSpaceFormat.INDIVIDUAL,
            true));
  }

  private StudyPlanSpace placement(
      final StudyPlan plan, final AcademicSpace space, final int order) {
    return persist(
        StudyPlanSpace.create(
            plan.getInstitution(),
            plan,
            space,
            null,
            RequirementType.REQUIRED,
            order,
            ApprovalMode.PROMOTION));
  }

  private CourseClass courseClass(
      final StudyPlanSpace placement,
      final AcademicYear year,
      final Instrument instrument,
      final Person teacher) {
    final var institution = placement.getInstitution();
    final var course = persist(Course.create(institution, placement, year, instrument));
    final var courseClass = persist(CourseClass.create(institution, course, 1));
    persist(CourseClassTeacher.create(institution, courseClass, teacher));
    return courseClass;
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

  private void finish(
      final Student student, final CourseClass courseClass, final AcademicEnrollmentStatus result) {
    enroll(student, courseClass).recordAcademicResult(result, Instant.now(), "Resultado");
  }

  private void grant(final @Nullable UUID onlyPath) {
    final UUID role = UUID.randomUUID();
    final UUID assignment = UUID.randomUUID();
    tx(
        () -> {
          jdbcTemplate.update(
              "INSERT INTO roles (role_id, code, name, scope, is_system, institution_id, created_at, updated_at) VALUES (?, ?, 'Reportes', 'INSTITUTION', false, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              role,
              "REPORT_" + role,
              f.institutionId());
          jdbcTemplate.update(
              "INSERT INTO role_permissions (role_id, permission_id) SELECT ?, permission_id FROM permissions WHERE code = ?",
              role,
              PermissionCode.COURSE_ENROLLMENT_READ.getCode());
          jdbcTemplate.update(
              "INSERT INTO person_role_assignments (person_role_assignment_id, person_id, role_id, institution_id, created_at, updated_at) VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              assignment,
              f.readerId(),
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
    authenticate();
  }

  private void authenticate() {
    final var principal =
        JwtAuthenticatedUser.builder()
            .userId(UUID.randomUUID())
            .personId(f.readerId())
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

  private record Fixture(UUID institutionId, UUID readerId, UUID yearId, UUID pathId) {}
}
