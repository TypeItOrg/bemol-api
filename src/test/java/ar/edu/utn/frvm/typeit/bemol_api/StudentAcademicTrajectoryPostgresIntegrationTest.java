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
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentSource;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetStudentAcademicTrajectoryReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.PersonNotFoundException;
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
class StudentAcademicTrajectoryPostgresIntegrationTest extends DatabaseMigrationTestSupport {
  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired GetStudentAcademicTrajectoryReportUseCase report;

  private Fixture f =
      new Fixture(
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0),
          new UUID(0, 0));

  @BeforeEach
  void setUpTrajectoryData() {
    f =
        tx(
            () -> {
              final var institution =
                  InstitutionalTestData.createInstitution(em, "traj-" + UUID.randomUUID());
              final var otherInstitution =
                  InstitutionalTestData.createInstitution(em, "other-" + UUID.randomUUID());
              final var reader = persist(InstitutionalTestData.person(institution, "00030001"));

              final var profPath = persist(TrainingPath.create(institution, "Profesorado", null));
              final var profPlan =
                  persist(
                      StudyPlan.create(
                          institution,
                          profPath,
                          "Plan Profesorado",
                          LocalDate.of(2024, 1, 1),
                          null));
              profPlan.activate();
              final var profLevel1 = persist(AcademicLevel.create(profPlan, "Nivel 1", 1, null));

              final var cavPath = persist(TrainingPath.create(institution, "CAV", null));
              final var cavPlan =
                  persist(
                      StudyPlan.create(
                          institution, cavPath, "Plan CAV", LocalDate.of(2024, 1, 1), null));
              cavPlan.activate();
              final var cavLevel1 = persist(AcademicLevel.create(cavPlan, "Nivel 1", 1, null));

              final var y2024 = year(institution, 2024);
              final var y2025 = year(institution, 2025);
              final var y2026 = year(institution, 2026);

              final var audioPlacement =
                  spacePlacement(profPlan, profLevel1, "Audioperceptiva I", 1);
              final var harmonyPlacement = spacePlacement(profPlan, profLevel1, "Armonía I", 2);
              final var choirPlacement = spacePlacement(profPlan, profLevel1, "Coro I", 3);
              final var cavPlacement = spacePlacement(cavPlan, cavLevel1, "Lenguaje Musical", 1);

              final var student = student(institution, "00030011", "LEG-2024");
              final var emptyStudent = student(institution, "00030012", "LEG-EMPTY");
              final var foreignStudent = student(otherInstitution, "00030013", "LEG-OTHER");

              // Retake: regularized in 2024, passed in 2025 -> should report only 2025 PASSED.
              enroll(student, courseClass(audioPlacement, y2024))
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.REGULARIZED,
                      Instant.parse("2024-12-01T00:00:00Z"),
                      "Regularizada");
              enroll(student, courseClass(audioPlacement, y2025))
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PASSED,
                      Instant.parse("2025-12-01T00:00:00Z"),
                      "Aprobada");

              // Retake failed in 2025 -> preserves valid 2024 REGULARIZED.
              enroll(student, courseClass(harmonyPlacement, y2024))
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.REGULARIZED,
                      Instant.parse("2024-12-05T00:00:00Z"),
                      "Regularizada");
              enroll(student, courseClass(harmonyPlacement, y2025))
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.FAILED,
                      Instant.parse("2025-12-05T00:00:00Z"),
                      "Desaprobada");

              // Withdrawn and in-progress enrollments must be excluded.
              enroll(student, courseClass(choirPlacement, y2024))
                  .withdraw(
                      CourseEnrollmentStatus.WITHDRAWN,
                      Instant.parse("2024-06-01T00:00:00Z"),
                      null,
                      "Baja");
              enroll(student, courseClass(choirPlacement, y2026));

              // CAV achievement -> PROMOTED in 2025.
              enroll(student, courseClass(cavPlacement, y2025))
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.PROMOTED,
                      Instant.parse("2025-11-20T00:00:00Z"),
                      "Promocionada");

              em.flush();

              return new Fixture(
                  institution.getId(),
                  reader.getId(),
                  student.getId(),
                  emptyStudent.getId(),
                  foreignStudent.getId(),
                  requireNonNull(profPath.getId()));
            });
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void reportsDeduplicatedAchievementsAcrossYearsAndTrainingPaths() {
    grant(null);

    final var result = report.execute(f.institutionId(), f.studentId());

    assertThat(result.studentId()).isEqualTo(f.studentId());
    assertThat(result.totalCount()).isEqualTo(3);
    assertThat(result.passedCount()).isEqualTo(1);
    assertThat(result.promotedCount()).isEqualTo(1);
    assertThat(result.regularizedCount()).isEqualTo(1);
    assertThat(result.items())
        .extracting(
            item -> item.trainingPathName(),
            item -> item.studyPlanName(),
            item -> item.academicLevelName(),
            item -> item.academicSpaceName(),
            item -> item.academicStatus(),
            item -> item.academicYear())
        .containsExactly(
            tuple(
                "CAV",
                "Plan CAV",
                "Nivel 1",
                "Lenguaje Musical",
                AcademicEnrollmentStatus.PROMOTED,
                2025),
            tuple(
                "Profesorado",
                "Plan Profesorado",
                "Nivel 1",
                "Audioperceptiva I",
                AcademicEnrollmentStatus.PASSED,
                2025),
            tuple(
                "Profesorado",
                "Plan Profesorado",
                "Nivel 1",
                "Armonía I",
                AcademicEnrollmentStatus.REGULARIZED,
                2024));
  }

  @Test
  void restrictsTrajectoryToAuthorizedTrainingPaths() {
    grant(f.profesoradoPathId());

    final var result = report.execute(f.institutionId(), f.studentId());

    assertThat(result.totalCount()).isEqualTo(2);
    assertThat(result.promotedCount()).isZero();
    assertThat(result.items())
        .extracting(item -> item.trainingPathName(), item -> item.academicSpaceName())
        .containsExactly(
            tuple("Profesorado", "Audioperceptiva I"), tuple("Profesorado", "Armonía I"));
  }

  @Test
  void returnsEmptyTrajectoryWhenStudentHasNoAchievementsAndRejectsForeignStudent() {
    grant(null);

    final var empty = report.execute(f.institutionId(), f.emptyStudentId());
    assertThat(empty.totalCount()).isZero();
    assertThat(empty.items()).isEmpty();

    assertThatThrownBy(() -> report.execute(f.institutionId(), f.foreignStudentId()))
        .isInstanceOf(PersonNotFoundException.class);
  }

  private void grant(final @Nullable UUID trainingPathId) {
    tx(
        () -> {
          final UUID role = UUID.randomUUID();
          final UUID assignment = UUID.randomUUID();
          jdbcTemplate.update(
              "INSERT INTO roles (role_id, institution_id, scope, code, name, is_system, created_at, updated_at) "
                  + "VALUES (?, ?, 'INSTITUTION', ?, 'Traj Reader', false, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              role,
              f.institutionId(),
              "TRAJ_READ_" + role);
          jdbcTemplate.update(
              "INSERT INTO role_permissions (role_id, permission_id) "
                  + "SELECT ?, permission_id FROM permissions WHERE code = ?",
              role,
              PermissionCode.COURSE_ENROLLMENT_READ.getCode());
          jdbcTemplate.update(
              "INSERT INTO person_role_assignments (person_role_assignment_id, person_id, role_id, institution_id, access_scope, created_at, updated_at) "
                  + "VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              assignment,
              f.readerId(),
              role,
              f.institutionId(),
              trainingPathId == null ? "INSTITUTION" : "TRAINING_PATHS");
          if (trainingPathId != null) {
            jdbcTemplate.update(
                "INSERT INTO person_role_assignment_training_paths (person_role_assignment_id, training_path_id) VALUES (?, ?)",
                assignment,
                trainingPathId);
          }

          return true;
        });

    final var principal =
        new JwtAuthenticatedUser(
            UUID.randomUUID(),
            f.readerId(),
            "00030001",
            f.institutionId(),
            UUID.randomUUID(),
            "token-traj");
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
  }

  private StudyPlanSpace spacePlacement(
      final StudyPlan plan, final AcademicLevel level, final String name, final int displayOrder) {
    final var space =
        persist(
            AcademicSpace.create(
                plan.getInstitution(),
                name,
                null,
                AcademicSpaceType.SUBJECT,
                AcademicSpaceFormat.GRUPAL,
                false));
    return persist(
        StudyPlanSpace.create(
            plan.getInstitution(),
            plan,
            space,
            level,
            RequirementType.REQUIRED,
            displayOrder,
            ApprovalMode.PROMOTION));
  }

  private AcademicYear year(final Institution institution, final int value) {
    return persist(
        AcademicYear.create(
            institution,
            value,
            LocalDate.of(value, 1, 1),
            LocalDate.of(value, 12, 31),
            LocalDate.of(value, 1, 1)));
  }

  private CourseClass courseClass(final StudyPlanSpace placement, final AcademicYear year) {
    final var course = persist(Course.create(placement.getInstitution(), placement, year, null));
    return persist(CourseClass.create(placement.getInstitution(), course, 1));
  }

  private Student student(
      final Institution institution, final String document, final String fileNumber) {
    final var person = persist(InstitutionalTestData.person(institution, document));
    return persist(
        Student.builder()
            .institution(institution)
            .person(person)
            .fileNumber(fileNumber)
            .enrollmentDate(LocalDate.of(2024, 1, 1))
            .build());
  }

  private CourseEnrollment enroll(final Student student, final CourseClass courseClass) {
    return persist(
        CourseEnrollment.create(
            student.getInstitution(),
            student,
            courseClass.getCourse(),
            courseClass,
            CourseEnrollmentSource.MANUAL,
            null,
            Instant.parse("2024-03-01T00:00:00Z")));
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
      UUID studentId,
      UUID emptyStudentId,
      UUID foreignStudentId,
      UUID profesoradoPathId) {}
}
