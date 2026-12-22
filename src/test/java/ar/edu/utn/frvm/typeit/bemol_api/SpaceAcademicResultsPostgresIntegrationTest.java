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
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentSource;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceAcademicResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetSpaceAcademicResultDetailUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetSpaceAcademicResultsReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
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
class SpaceAcademicResultsPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired GetSpaceAcademicResultsReportUseCase summaryReport;
  @Autowired GetSpaceAcademicResultDetailUseCase detailReport;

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
                  InstitutionalTestData.createInstitution(em, "space-res-" + UUID.randomUUID());
              final var reader = persist(InstitutionalTestData.person(institution, "41000001"));

              final var year2026 = year(institution, 2026);
              final var year2025 = year(institution, 2025);

              final var t1 = persist(TrainingPath.create(institution, "T1", null));
              final var p1 = activePlan(institution, t1, "Plan P1");
              final var level1 = persist(AcademicLevel.create(p1, "Nivel 1", 1, null));
              final var level2 = persist(AcademicLevel.create(p1, "Nivel 2", 2, null));

              final var t2 = persist(TrainingPath.create(institution, "T2", null));
              final var p2 = activePlan(institution, t2, "Plan P2");
              final var t2Level1 = persist(AcademicLevel.create(p2, "Nivel 1", 1, null));

              final var t3 = persist(TrainingPath.create(institution, "T3 Sin Aprobaciones", null));
              final var p3 = activePlan(institution, t3, "Plan P3");
              final var t3Level1 = persist(AcademicLevel.create(p3, "Nivel 1", 1, null));

              final var spaceX = space(institution, "Espacio X");
              final var spaceY = space(institution, "Espacio Y");

              final var xT1P1L1 = placement(institution, p1, spaceX, level1, 1);
              final var xT1P1L2 = placement(institution, p1, spaceX, level2, 1);
              final var xT2P2L1 = placement(institution, p2, spaceX, t2Level1, 1);
              final var yT3P3L1 = placement(institution, p3, spaceY, t3Level1, 1);

              final var e1 = student(institution, "41000101");
              final var e2 = student(institution, "41000102");
              final var e3 = student(institution, "41000103");
              final var e4 = student(institution, "41000104");
              final var e5 = student(institution, "41000105");
              final var e6 = student(institution, "41000106");
              final var e7 = student(institution, "41000107");
              final var e8 = student(institution, "41000108");
              final var e9 = student(institution, "41000109");

              // 2026 / T1 / P1 / Nivel 1 / Espacio X (CP-CSMFB-201-01):
              // E1 has prior attempts: FAILED (2024), PASSED (2025), WITHDRAWN (2026 class B),
              // and PASSED (2026 class A). Across years or in 2026, E1 must be counted once.
              final var year2024 = year(institution, 2024);
              enroll(e1, courseClass(xT1P1L1, year2024, 1))
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.FAILED,
                      Instant.parse("2024-12-01T12:00:00Z"),
                      "Desaprobado 2024");

              final var xL1Class2025 = courseClass(xT1P1L1, year2025, 1);
              enroll(e1, xL1Class2025)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PASSED,
                      Instant.parse("2025-12-01T12:00:00Z"),
                      "Aprobado previo 2025");
              enroll(e8, xL1Class2025)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PASSED,
                      Instant.parse("2025-12-02T12:00:00Z"),
                      "Aprobado 2025");

              final var xL1Course2026 =
                  persist(Course.create(institution, xT1P1L1, year2026, null));
              final var xL1Class2026A = persist(CourseClass.create(institution, xL1Course2026, 1));
              final var xL1Class2026B = persist(CourseClass.create(institution, xL1Course2026, 2));

              enroll(e1, xL1Class2026B)
                  .withdraw(
                      CourseEnrollmentStatus.WITHDRAWN,
                      Instant.parse("2026-04-10T12:00:00Z"),
                      null,
                      "Cambio de comisión");
              em.flush();
              enroll(e1, xL1Class2026A)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PASSED,
                      Instant.parse("2026-11-10T12:00:00Z"),
                      "Aprobado 2026");
              enroll(e2, xL1Class2026A)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PROMOTED,
                      Instant.parse("2026-11-15T12:00:00Z"),
                      "Promocionado");
              enroll(e3, xL1Class2026A)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.REGULARIZED,
                      Instant.parse("2026-11-20T12:00:00Z"),
                      "Regularizado");
              enroll(e4, xL1Class2026A)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.FAILED,
                      Instant.parse("2026-11-21T12:00:00Z"),
                      "Desaprobado");
              // E5 remains non-definitive (IN_PROGRESS)
              enroll(e5, xL1Class2026A);
              // Withdrawn enrollment must not count
              enroll(e9, xL1Class2026B)
                  .withdraw(CourseEnrollmentStatus.WITHDRAWN, Instant.now(), null, "Baja");

              // Homonymous Espacio X in Nivel 2 of T1 / P1
              enroll(e6, courseClass(xT1P1L2, year2026, 1))
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PASSED,
                      Instant.parse("2026-11-22T12:00:00Z"),
                      "Aprobado Nivel 2");

              // Homonymous Espacio X in T2 / P2
              enroll(e7, courseClass(xT2P2L1, year2026, 1))
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PROMOTED,
                      Instant.parse("2026-11-23T12:00:00Z"),
                      "Promocionado T2");

              // 2026 / T3 / P3 / Espacio Y (CP-CSMFB-201-02): only excluded/regularized states, 0
              // approvals
              final var yClass2026 = courseClass(yT3P3L1, year2026, 1);
              enroll(e3, yClass2026)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.REGULARIZED,
                      Instant.parse("2026-11-25T12:00:00Z"),
                      "Solo regularizado");
              enroll(e4, yClass2026)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.FAILED,
                      Instant.parse("2026-11-26T12:00:00Z"),
                      "Desaprobado");
              enroll(e5, yClass2026);

              // 2025 / T3 / P3 / Espacio Y: only FAILED and IN_PROGRESS -> zero spaces in report
              final var yClass2025 = courseClass(yT3P3L1, year2025, 1);
              enroll(e4, yClass2025)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.FAILED,
                      Instant.parse("2025-11-26T12:00:00Z"),
                      "Desaprobado");
              enroll(e5, yClass2025);

              em.flush();

              return new Fixture(
                  institution.getId(),
                  reader.getId(),
                  year2026.getId(),
                  year2025.getId(),
                  t1.getId(),
                  t2.getId(),
                  t3.getId(),
                  p1.getId(),
                  p2.getId(),
                  p3.getId(),
                  level1.getId(),
                  level2.getId(),
                  xT1P1L1.getId(),
                  xT1P1L2.getId(),
                  xT2P2L1.getId(),
                  yT3P3L1.getId(),
                  e1.getId(),
                  e2.getId(),
                  e3.getId());
            });
  }

  @AfterEach
  void clearPrincipal() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void countsUniqueApprovalsBySpaceAppliesFiltersAndDistinguishesHomonymousSpaces() {
    grant(null);

    // Filter by T1 + P1 + 2026 combined: homonymous Espacio X separated by Nivel 1 and Nivel 2
    final var combined =
        summaryReport.execute(f.institutionId(), f.year2026Id(), f.t1Id(), f.p1Id(), null);

    assertThat(combined.approvedTotal()).isEqualTo(3);
    assertThat(combined.regularizedTotal()).isEqualTo(1);
    assertThat(combined.availableLevels())
        .extracting(level -> level.name())
        .containsExactly("Nivel 1", "Nivel 2");
    assertThat(combined.spaces())
        .extracting(
            s -> s.studyPlanSpaceId(),
            s -> s.academicSpaceName(),
            s -> s.academicLevelName(),
            s -> s.approvedCount(),
            s -> s.regularizedCount())
        .containsExactly(
            tuple(f.xT1P1L1Id(), "Espacio X", "Nivel 1", 2, 1),
            tuple(f.xT1P1L2Id(), "Espacio X", "Nivel 2", 1, 0));

    // Filter additionally by Nivel 1 -> exactly 2 approvals (E1 counted once, E2 promoted)
    final var level1Only =
        summaryReport.execute(f.institutionId(), f.year2026Id(), f.t1Id(), f.p1Id(), f.level1Id());

    assertThat(level1Only.approvedTotal()).isEqualTo(2);
    assertThat(level1Only.regularizedTotal()).isEqualTo(1);
    assertThat(level1Only.spaces())
        .extracting(s -> s.studyPlanSpaceId(), s -> s.approvedCount(), s -> s.regularizedCount())
        .containsExactly(tuple(f.xT1P1L1Id(), 2, 1));

    // Filter separately by T1 only (across 2025 + 2026 -> E1 + E2 + E8 in Nivel 1 = 3 approvals)
    final var byT1Only = summaryReport.execute(f.institutionId(), null, f.t1Id(), null, null);
    assertThat(byT1Only.spaces())
        .extracting(s -> s.studyPlanSpaceId(), s -> s.approvedCount(), s -> s.regularizedCount())
        .containsExactly(tuple(f.xT1P1L1Id(), 3, 1), tuple(f.xT1P1L2Id(), 1, 0));

    // Filter separately by P1 only
    final var byP1Only = summaryReport.execute(f.institutionId(), null, null, f.p1Id(), null);
    assertThat(byP1Only.spaces())
        .extracting(s -> s.studyPlanSpaceId(), s -> s.approvedCount())
        .containsExactly(tuple(f.xT1P1L1Id(), 3), tuple(f.xT1P1L2Id(), 1));

    // Filter separately by 2026 only -> distinguishes homonymous Espacio X across T1/L1, T1/L2, T2
    final var byYear2026Only =
        summaryReport.execute(f.institutionId(), f.year2026Id(), null, null, null);
    assertThat(byYear2026Only.spaces())
        .extracting(
            s -> s.studyPlanSpaceId(),
            s -> s.trainingPathName(),
            s -> s.academicLevelName(),
            s -> s.approvedCount(),
            s -> s.regularizedCount())
        .containsExactly(
            tuple(f.xT1P1L1Id(), "T1", "Nivel 1", 2, 1),
            tuple(f.xT1P1L2Id(), "T1", "Nivel 2", 1, 0),
            tuple(f.xT2P2L1Id(), "T2", "Nivel 1", 1, 0),
            tuple(f.yT3P3L1Id(), "T3 Sin Aprobaciones", "Nivel 1", 0, 1));

    // Detail for Espacio X Nivel 1 in 2026: APPROVED returns E1 (PASSED) and E2 (PROMOTED) once
    final var approvedDetail =
        detailReport.execute(
            f.institutionId(), f.xT1P1L1Id(), f.year2026Id(), SpaceAcademicResultCategory.APPROVED);
    assertThat(approvedDetail.approvedCount()).isEqualTo(2);
    assertThat(approvedDetail.regularizedCount()).isEqualTo(1);
    assertThat(approvedDetail.students())
        .extracting(s -> s.studentId(), s -> s.academicStatus())
        .containsExactlyInAnyOrder(
            tuple(f.e1Id(), AcademicEnrollmentStatus.PASSED),
            tuple(f.e2Id(), AcademicEnrollmentStatus.PROMOTED));

    // Detail for REGULARIZED returns only E3
    final var regularizedDetail =
        detailReport.execute(
            f.institutionId(),
            f.xT1P1L1Id(),
            f.year2026Id(),
            SpaceAcademicResultCategory.REGULARIZED);
    assertThat(regularizedDetail.students())
        .extracting(s -> s.studentId(), s -> s.academicStatus())
        .containsExactly(tuple(f.e3Id(), AcademicEnrollmentStatus.REGULARIZED));
  }

  @Test
  void reportsZeroApprovalsForExcludedStatusesAndEnforcesAuthorizationScope() {
    grant(null);

    // 2026 / T3 / P3 has REGULARIZED + FAILED + IN_PROGRESS -> 0 approvals
    final var noApprovals2026 =
        summaryReport.execute(f.institutionId(), f.year2026Id(), f.t3Id(), f.p3Id(), null);
    assertThat(noApprovals2026.approvedTotal()).isZero();
    assertThat(noApprovals2026.regularizedTotal()).isEqualTo(1);
    assertThat(noApprovals2026.spaces())
        .extracting(s -> s.studyPlanSpaceId(), s -> s.approvedCount(), s -> s.regularizedCount())
        .containsExactly(tuple(f.yT3P3L1Id(), 0, 1));

    final var emptyApprovedDetail =
        detailReport.execute(
            f.institutionId(), f.yT3P3L1Id(), f.year2026Id(), SpaceAcademicResultCategory.APPROVED);
    assertThat(emptyApprovedDetail.approvedCount()).isZero();
    assertThat(emptyApprovedDetail.students()).isEmpty();

    // 2025 / T3 / P3 has ONLY FAILED + IN_PROGRESS -> completely empty spaces list
    final var noResults2025 =
        summaryReport.execute(f.institutionId(), f.year2025Id(), f.t3Id(), f.p3Id(), null);
    assertThat(noResults2025.approvedTotal()).isZero();
    assertThat(noResults2025.regularizedTotal()).isZero();
    assertThat(noResults2025.spaces()).isEmpty();

    // Unauthorized user U0 (authenticated without COURSE_ENROLLMENT_READ)
    final UUID u0PersonId =
        tx(
            () ->
                persist(
                        InstitutionalTestData.person(
                            em.getReference(Institution.class, f.institutionId()), "41009999"))
                    .getId());
    authenticate(u0PersonId);

    final var unauthorizedSummary =
        summaryReport.execute(f.institutionId(), f.year2026Id(), f.t1Id(), f.p1Id(), null);
    assertThat(unauthorizedSummary.approvedTotal()).isZero();
    assertThat(unauthorizedSummary.regularizedTotal()).isZero();
    assertThat(unauthorizedSummary.spaces()).isEmpty();

    assertThatThrownBy(
            () ->
                detailReport.execute(
                    f.institutionId(),
                    f.xT1P1L1Id(),
                    f.year2026Id(),
                    SpaceAcademicResultCategory.APPROVED))
        .isInstanceOf(ScopedResourceNotFoundException.class);

    // Training-path scoped user (only T1) cannot access T2 space detail or rows
    grant(f.t1Id());

    final var scopedSummary =
        summaryReport.execute(f.institutionId(), f.year2026Id(), null, null, null);
    assertThat(scopedSummary.spaces()).extracting(s -> s.trainingPathName()).containsOnly("T1");

    assertThatThrownBy(
            () ->
                detailReport.execute(
                    f.institutionId(),
                    f.xT2P2L1Id(),
                    f.year2026Id(),
                    SpaceAcademicResultCategory.ALL))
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
                                em.getReference(Institution.class, f.institutionId()), "41008888"))
                        .getId());
    tx(
        () -> {
          jdbcTemplate.update(
              "INSERT INTO roles (role_id, code, name, scope, is_system, institution_id, created_at, updated_at) VALUES (?, ?, ?, 'INSTITUTION', false, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              role,
              "SPACE_REP_" + role,
              "Reportes " + role,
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
      UUID t3Id,
      UUID p1Id,
      UUID p2Id,
      UUID p3Id,
      UUID level1Id,
      UUID level2Id,
      UUID xT1P1L1Id,
      UUID xT1P1L2Id,
      UUID xT2P2L1Id,
      UUID yT3P3L1Id,
      UUID e1Id,
      UUID e2Id,
      UUID e3Id) {}
}
