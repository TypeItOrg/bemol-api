package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.edu.utn.frvm.typeit.bemol_api.academic.controllers.AcademicSelectionOptionsController;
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
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpaceInstrument;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicYearStatus;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseStatus;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.InstrumentIcon;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicYearNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.InstrumentNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.StudyPlanSpaceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.TrainingPathNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.AcademicSelectionOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.RevokePersonRoleUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.PaginatedResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers.ApplicationReportController;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers.CourseEnrollmentController;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers.DemographicReportController;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers.InstitutionalAcademicReportController;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers.InstitutionalReportExportController;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers.SpaceResultController;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers.StudentHistoryController;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers.TeacherReportController;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantEducationBackground;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.ApplicantPreference;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollmentHistory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollmentSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseIndividualSlot;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplicationCourse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentForm;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentFormBaseDefinition;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentFormDefinition;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentFormVersion;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentPeriod;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentPeriodOffering;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicReportSection;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentSource;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentFormNativeBlock;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentPeriodStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.DemographicReportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApplicationReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentExportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentExportQuery.View;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceResultQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryOption.Kind;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentHistoryQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherReportQuery;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.RecordedSex;
import ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData;
import ar.edu.utn.frvm.typeit.bemol_api.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.assertj.core.groups.Tuple;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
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
  @Autowired InstitutionalAcademicReportController controller;
  @Autowired InstitutionalReportExportController export;
  @Autowired DemographicReportController demographics;
  @Autowired TeacherReportController teacherReports;
  @Autowired SpaceResultController spaceReports;
  @Autowired StudentHistoryController studentHistory;
  @Autowired ApplicationReportController applicationReports;
  @Autowired CourseEnrollmentController enrollmentController;
  @Autowired AcademicSelectionOptionsController options;
  @Autowired RevokePersonRoleUseCase revokeRole;

  private Fixture f;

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
              final var otherPlan = plan(institution, "CAV");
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
              final var violin = courseClass(otherPlan, year, "Violín", 1, otherTeacher);
              enroll(third, violin);

              // Two cycles ago is part of the history; seven cycles ago is not.
              final var professoradoOnlyYear = year(institution, YEAR - 2);
              enroll(first, courseClass(plan, professoradoOnlyYear, "Coro", 3, teacher));
              enroll(first, courseClass(plan, year(institution, YEAR - 7), "Canto", 4, teacher));
              em.flush();

              return new Fixture(
                  institution.getId(),
                  reader.getId(),
                  year.getId(),
                  requireNonNull(plan.getTrainingPath()).getId(),
                  otherPlan.getTrainingPath().getId(),
                  professoradoOnlyYear.getId(),
                  requireNonNull(guitar.getCourse().getInstrument()).getId(),
                  requireNonNull(violin.getCourse().getInstrument()).getId());
            });
  }

  @AfterEach
  void clearPrincipal() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void summarizesTheWholeInstitution() {
    grant(null);

    final var result = report.execute(f.institutionId(), f.yearId(), null);

    assertThat(result.cycle()).isEqualTo(new AcademicCycleActivityResponse(YEAR, 3, 2, 2, 1, 1));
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
            tuple("Violín", InstrumentIcon.PIANO, 1L, 1L),
            tuple("Canto", InstrumentIcon.PIANO, 0L, 0L),
            tuple("Coro", InstrumentIcon.PIANO, 0L, 0L),
            tuple("Piano", InstrumentIcon.PIANO, 0L, 0L));
  }

  @Test
  void limitsEveryFigureToTheAllowedTrainingPath() {
    grant(f.pathId());

    final var result = report.execute(f.institutionId(), f.yearId(), null);

    assertThat(result.cycle()).isEqualTo(new AcademicCycleActivityResponse(YEAR, 2, 1, 1, 1, 1));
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

    final var result = report.execute(f.institutionId(), f.yearId(), null);

    assertThat(result.approvedSpaces())
        .extracting(item -> item.name(), item -> item.trainingPathName(), item -> item.count())
        .containsExactly(
            tuple("Conjunto", "Ciclo básico", 2L),
            tuple("Conjunto", "Ciclo avanzado", 1L),
            tuple("Guitarra", "Profesorado", 1L));
    assertThat(
            requireNonNull(result.approvedSpaces()).stream().mapToLong(item -> item.count()).sum())
        .isEqualTo(4);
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

    final var result = report.execute(f.institutionId(), f.yearId(), null);

    assertThat(result.teachers())
        .extracting(item -> item.id(), item -> item.count())
        .contains(tuple(teachers.get(0), 0L), tuple(teachers.get(1), 0L));
    assertThat(requireNonNull(result.cycle()).students()).isEqualTo(3);
    assertThat(requireNonNull(result.cycle()).withdrawn()).isEqualTo(2);
  }

  @Test
  void deniesReportAccessWithOnlyTheGeneralEnrollmentPermission() {
    grant(null, PermissionCode.COURSE_ENROLLMENT_READ);

    assertThatThrownBy(() -> controller.get(f.institutionId(), f.yearId(), null))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(
            () -> enrollmentController.countStudentsByInstrument(f.institutionId(), f.yearId()))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void listsTheEnrollmentsOfAnInstrument() {
    grant(null);
    final UUID guitar =
        enrollmentController.countStudentsByInstrument(f.institutionId(), f.yearId()).stream()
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

    assertThatThrownBy(() -> report.execute(fixtures.firstInstitutionId(), f.yearId(), null))
        .isInstanceOf(AcademicYearNotFoundException.class);
  }

  @Test
  void isolatesCrossedReportGrantsAndRechecksRevocation() {
    final UUID instrumentGrant = grant(f.cavPathId(), PermissionCode.REPORT_INSTRUMENTS_READ);
    grant(f.pathId(), PermissionCode.REPORT_TEACHERS_READ);
    final var page = PageRequest.of(0, 1);

    final var dashboard = controller.get(f.institutionId(), f.yearId(), null);
    assertThat(dashboard.cycle()).isNull();
    assertThat(dashboard.history()).isNull();
    assertThat(dashboard.approvedSpaces()).isNull();
    assertThat(dashboard.teachers()).extracting(item -> item.count()).containsExactly(2L);
    assertThat(dashboard.instruments())
        .extracting(item -> item.instrumentName(), item -> item.totalStudents())
        .containsExactly(tuple("Violín", 1L));
    final var teacherList =
        controller.get(f.institutionId(), f.yearId(), AcademicReportSection.TEACHERS);
    assertThat(teacherList.teachers()).hasSize(1);
    assertThat(teacherList.instruments()).isNull();
    assertThatThrownBy(
            () -> controller.get(f.institutionId(), f.yearId(), AcademicReportSection.APPROVALS))
        .isInstanceOf(AccessDeniedException.class);

    assertThat(yearOptions(PermissionCode.REPORT_INSTRUMENTS_READ, null, page).totalItems())
        .isEqualTo(1);
    assertThat(yearOptions(PermissionCode.REPORT_TEACHERS_READ, null, page).totalItems())
        .isEqualTo(3);
    assertThat(
            yearOptions(PermissionCode.REPORT_INSTRUMENTS_READ, f.professoradoOnlyYearId(), page)
                .items())
        .isEmpty();
    assertThat(
            yearOptions(PermissionCode.REPORT_TEACHERS_READ, f.professoradoOnlyYearId(), page)
                .items())
        .hasSize(1);
    assertThat(
            options
                .institutional(
                    f.institutionId(),
                    "academic-years",
                    null,
                    null,
                    null,
                    f.pathId(),
                    null,
                    PermissionCode.REPORT_INSTRUMENTS_READ,
                    null,
                    page)
                .items())
        .isEmpty();
    assertThatThrownBy(() -> yearOptions(null, null, page))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(
            () ->
                controller.get(
                    f.institutionId(),
                    f.professoradoOnlyYearId(),
                    AcademicReportSection.INSTRUMENTS))
        .isInstanceOf(AcademicYearNotFoundException.class);

    final var detail =
        controller.instrument(
            f.institutionId(), f.violinId(), f.yearId(), null, null, null, null, page);
    assertThat(detail.enrollments().totalItems()).isEqualTo(1);
    assertThat(detail.enrollments().items())
        .extracting(row -> row.trainingPathName())
        .containsExactly("CAV");
    assertThatThrownBy(
            () ->
                controller.instrument(
                    f.institutionId(), f.guitarId(), f.yearId(), null, null, null, null, page))
        .isInstanceOf(InstrumentNotFoundException.class);
    assertThatThrownBy(
            () ->
                enrollmentController.list(
                    f.institutionId(), null, null, f.yearId(), f.violinId(), page))
        .isInstanceOf(AccessDeniedException.class);

    revokeGrant(instrumentGrant);

    assertThatThrownBy(
            () ->
                controller.instrument(
                    f.institutionId(), f.violinId(), f.yearId(), null, null, null, null, page))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(
            () -> enrollmentController.countStudentsByInstrument(f.institutionId(), f.yearId()))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> yearOptions(PermissionCode.REPORT_INSTRUMENTS_READ, null, page))
        .isInstanceOf(AccessDeniedException.class);
    assertThat(controller.get(f.institutionId(), f.yearId(), null).instruments()).isNull();
    assertThat(controller.get(f.institutionId(), f.yearId(), null).teachers()).hasSize(1);
  }

  @Test
  void ranksAndPaginatesScopedInstrumentsWithAndWithoutOffer() {
    grant(f.pathId(), PermissionCode.REPORT_INSTRUMENTS_READ);
    final var pianoId =
        tx(
            () -> {
              final var institution = em.getReference(Institution.class, f.institutionId());
              final var year = em.getReference(AcademicYear.class, f.yearId());
              final var teacher = persist(InstitutionalTestData.person(institution, "00020041"));
              final var plan =
                  em.createQuery(
                          "SELECT plan FROM StudyPlan plan WHERE plan.trainingPath.id = :path",
                          StudyPlan.class)
                      .setParameter("path", f.pathId())
                      .getSingleResult();
              final var piano =
                  em.createQuery(
                          "SELECT instrument FROM Instrument instrument WHERE instrument.institution.id = :institution AND instrument.name = 'Piano'",
                          Instrument.class)
                      .setParameter("institution", f.institutionId())
                      .getSingleResult();
              final var pianoOne =
                  courseClass(
                      placement(plan, space(institution, "Piano I"), 10), year, piano, teacher);
              final var pianoTwo =
                  courseClass(
                      placement(plan, space(institution, "Piano II"), 11), year, piano, teacher);
              final var student = student(institution, "00020042");
              enroll(student, pianoOne);
              enroll(student, pianoTwo);
              finish(student(institution, "00020043"), pianoTwo, AcademicEnrollmentStatus.PASSED);

              submitApplicationWithoutEnrollment(plan, year, pianoOne.getCourse());

              final var emptyClass = courseClass(plan, year, "Arpa", 12, teacher);
              final var withoutOffer = instrument(institution, "Flauta");
              persist(
                  StudyPlanSpaceInstrument.create(
                      institution, emptyClass.getCourse().getStudyPlanSpace(), withoutOffer));
              instrument(institution, "Bandoneón");

              return piano.getId();
            });

    final var rank =
        requireNonNull(controller.get(f.institutionId(), f.yearId(), null).instruments());
    final var first =
        controller.instruments(
            f.institutionId(), f.yearId(), f.pathId(), null, null, PageRequest.of(0, 2));
    final var second =
        controller.instruments(
            f.institutionId(), f.yearId(), f.pathId(), null, null, PageRequest.of(1, 2));

    assertThat(first.totalItems()).isEqualTo(4);
    assertThat(first.items()).containsExactlyElementsOf(rank.subList(0, 2));
    assertThat(second.items()).containsExactlyElementsOf(rank.subList(2, 4));
    assertThat(rank)
        .extracting(
            item -> item.instrumentName(),
            item -> item.enrolledStudents(),
            item -> item.totalStudents(),
            item -> item.hasOffer())
        .containsExactly(
            tuple("Guitarra", 1L, 2L, true),
            tuple("Piano", 1L, 2L, true),
            tuple("Arpa", 0L, 0L, true),
            tuple("Flauta", 0L, 0L, false));
    assertThat(
            controller
                .instruments(
                    f.institutionId(),
                    f.yearId(),
                    f.pathId(),
                    pianoId,
                    "PIÁNO",
                    PageRequest.of(0, 10))
                .items())
        .containsExactly(rank.get(1));
    assertThat(
            controller
                .instrumentOptions(
                    f.institutionId(), f.yearId(), f.pathId(), null, "fláu", PageRequest.of(0, 10))
                .items())
        .extracting(item -> item.name())
        .containsExactly("Flauta");
    final var fluteId = rank.get(3).instrumentId();
    final var page = PageRequest.of(0, 10);
    final var noOffer =
        controller.instrument(
            f.institutionId(), fluteId, f.yearId(), f.pathId(), null, null, null, page);
    assertThat(noOffer.instrument().hasOffer()).isFalse();
    assertThat(noOffer.enrollments().items()).isEmpty();
    assertThat(
            controller
                .instrumentClasses(f.institutionId(), fluteId, f.yearId(), f.pathId(), page)
                .items())
        .isEmpty();
    assertThat(
            controller
                .instrumentOptions(
                    f.institutionId(), f.yearId(), null, f.violinId(), null, PageRequest.of(0, 10))
                .items())
        .isEmpty();
    assertThatThrownBy(
            () ->
                controller.instruments(
                    f.institutionId(),
                    f.yearId(),
                    f.cavPathId(),
                    null,
                    null,
                    PageRequest.of(0, 10)))
        .isInstanceOf(TrainingPathNotFoundException.class);
    assertThatThrownBy(
            () ->
                controller.instruments(
                    f.institutionId(), f.yearId(), null, f.violinId(), null, PageRequest.of(0, 10)))
        .isInstanceOf(InstrumentNotFoundException.class);
    assertThat(
            options
                .institutional(
                    f.institutionId(),
                    "training-paths",
                    null,
                    null,
                    null,
                    null,
                    null,
                    PermissionCode.REPORT_INSTRUMENTS_READ,
                    null,
                    PageRequest.of(0, 10))
                .items())
        .extracting(item -> item.name())
        .containsExactly("Profesorado");
  }

  @Test
  void reportsRegularizationsAndApprovalsSeparatelyWithDeduplicatedScopedRosters()
      throws Exception {
    final var earlier = Instant.parse("2026-04-15T15:00:00Z");
    final var later = Instant.parse("2026-09-15T15:00:00Z");
    final var ids =
        tx(
            () -> {
              final var guitar = offeredCourse(f.guitarId());
              final var violin = offeredCourse(f.violinId());
              final var institution = guitar.getInstitution();
              final var teacher = persist(InstitutionalTestData.person(institution, "00020301"));
              final var plan = guitar.getStudyPlan();
              final var year = guitar.getAcademicYear();
              final var curricularSpace = space(institution, "Armonía de cámara");
              final var level = persist(AcademicLevel.create(plan, "Tercero", 3, null));
              final var placement =
                  persist(
                      StudyPlanSpace.create(
                          institution,
                          plan,
                          curricularSpace,
                          level,
                          RequirementType.REQUIRED,
                          31,
                          ApprovalMode.PROMOTION));
              final var first =
                  courseClass(placement, year, requireNonNull(guitar.getInstrument()), teacher);
              final var second =
                  courseClass(placement, year, requireNonNull(violin.getInstrument()), teacher);
              final var foreign =
                  courseClass(
                      placement(violin.getStudyPlan(), curricularSpace, 31),
                      year,
                      requireNonNull(violin.getInstrument()),
                      teacher);
              final var regularOnly =
                  courseClass(
                      placement(plan, space(institution, "Lectura"), 32),
                      year,
                      requireNonNull(guitar.getInstrument()),
                      teacher);
              final var failedOnly =
                  courseClass(
                      placement(plan, space(institution, "Análisis"), 33),
                      year,
                      requireNonNull(guitar.getInstrument()),
                      teacher);
              final var repeated = student(institution, "00020311");
              enrollAt(repeated, first, earlier)
                  .recordAcademicResult(AcademicEnrollmentStatus.PASSED, earlier, "Aprobación");
              enrollAt(repeated, second, later)
                  .recordAcademicResult(AcademicEnrollmentStatus.PROMOTED, later, "Promoción");
              final var regular = student(institution, "00020312");
              enrollAt(regular, first, earlier)
                  .recordAcademicResult(
                      AcademicEnrollmentStatus.REGULARIZED, earlier, "Regularización");
              enrollAt(regular, second, later)
                  .recordAcademicResult(AcademicEnrollmentStatus.REGULARIZED, later, "Recursada");
              finish(student(institution, "00020313"), foreign, AcademicEnrollmentStatus.PASSED);
              finish(
                  student(institution, "00020314"),
                  regularOnly,
                  AcademicEnrollmentStatus.REGULARIZED);
              finish(student(institution, "00020315"), failedOnly, AcademicEnrollmentStatus.FAILED);
              return new UUID[] {
                placement.getId(),
                foreign.getCourse().getStudyPlanSpace().getId(),
                regularOnly.getCourse().getStudyPlanSpace().getId(),
                plan.getId(),
                level.getId(),
                repeated.getId()
              };
            });
    final var grantId = grant(f.pathId(), PermissionCode.REPORT_SPACE_RESULTS_READ);
    final var all = new SpaceResultQuery(f.yearId(), f.pathId(), null, null, null, null, null);
    final var page = PageRequest.of(0, 10);
    final var summary = spaceReports.summary(f.institutionId(), all, page);

    assertThat(summary.items())
        .extracting(row -> row.name(), row -> row.count(), row -> row.regularizedCount())
        .containsExactly(
            tuple("Armonía de cámara", 1L, 1L),
            tuple("Guitarra", 1L, 0L),
            tuple("Lectura", 0L, 1L));
    final var filtered =
        new SpaceResultQuery(f.yearId(), f.pathId(), ids[3], ids[4], null, null, "armonia");
    assertThat(spaceReports.summary(f.institutionId(), filtered, PageRequest.of(0, 1)).totalItems())
        .isEqualTo(1);
    final var levelOptions =
        new SpaceResultQuery(f.yearId(), f.pathId(), ids[3], null, null, null, null);
    assertThat(spaceReports.levels(f.institutionId(), levelOptions, page).items())
        .singleElement()
        .satisfies(level -> assertThat(level.id()).isEqualTo(ids[4]));
    final var dashboard =
        report.execute(f.institutionId(), f.yearId(), AcademicReportSection.APPROVALS);
    assertThat(
            requireNonNull(dashboard.approvedSpaces()).stream().mapToLong(row -> row.count()).sum())
        .isEqualTo(2);

    final var approvals =
        new SpaceResultQuery(
            f.yearId(), f.pathId(), ids[3], ids[4], ids[0], SpaceResultCategory.APPROVED, null);
    final var approvalsRoster =
        requireNonNull(spaceReports.roster(f.institutionId(), approvals, page).getBody());
    assertThat(approvalsRoster.students().items())
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.id()).isEqualTo(ids[5]);
              assertThat(row.academicStatus()).isEqualTo(AcademicEnrollmentStatus.PROMOTED);
            });
    assertThat(approvalsRoster.students().totalItems()).isEqualTo(approvalsRoster.space().count());
    final var regular =
        new SpaceResultQuery(
            f.yearId(), f.pathId(), null, null, ids[0], SpaceResultCategory.REGULARIZED, null);
    assertThat(
            requireNonNull(spaceReports.roster(f.institutionId(), regular, page).getBody())
                .students()
                .totalItems())
        .isEqualTo(1);
    final var empty =
        new SpaceResultQuery(
            f.yearId(), f.pathId(), null, null, ids[2], SpaceResultCategory.APPROVED, null);
    assertThat(
            requireNonNull(spaceReports.roster(f.institutionId(), empty, page).getBody())
                .students()
                .items())
        .isEmpty();

    assertThat(requireNonNull(spaceReports.pdf(f.institutionId(), all).getBody()).rows())
        .hasSize(3);
    assertThat(requireNonNull(spaceReports.pdf(f.institutionId(), approvals).getBody()).rows())
        .singleElement()
        .satisfies(row -> assertThat(row.getLast()).isEqualTo("Promocionado"));
    try (final var workbook =
        WorkbookFactory.create(
            new ByteArrayInputStream(
                requireNonNull(spaceReports.xlsx(f.institutionId(), regular).getBody())))) {
      final var rows = workbook.getSheet("Resultados");
      assertThat(rows.getLastRowNum()).isEqualTo(1);
      assertThat(rows.getRow(1).getCell(2).getStringCellValue()).isEqualTo("Regularizado");
    }

    grant(f.cavPathId(), PermissionCode.REPORT_TEACHERS_READ);
    final var foreign =
        new SpaceResultQuery(
            f.yearId(), null, null, null, ids[1], SpaceResultCategory.APPROVED, null);
    assertThatThrownBy(() -> spaceReports.pdf(f.institutionId(), foreign))
        .isInstanceOf(StudyPlanSpaceNotFoundException.class);
    performWithCurrentAuth(
            get(
                    "/api/v1/institutions/{id}/academic-reports/space-results/roster",
                    f.institutionId())
                .param("academicYearId", f.yearId().toString())
                .param("spaceId", ids[0].toString())
                .param("category", "APPROVED")
                .param("size", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.students.totalItems").value(1))
        .andExpect(jsonPath("$.students.items[0].academicStatus").value("PROMOTED"));
    revokeGrant(grantId);
    assertThatThrownBy(() -> spaceReports.xlsx(f.institutionId(), approvals))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void showsSharedTeacherClassesDistinctStudentsAndScopedExports() throws Exception {
    final var fixture =
        tx(
            () -> {
              final var guitar = offeredCourse(f.guitarId());
              final var violin = offeredCourse(f.violinId());
              final var institution = guitar.getInstitution();
              final var firstTeacher =
                  persist(InstitutionalTestData.person(institution, "00020201"));
              firstTeacher.updateIdentity(
                  "Álvaro",
                  "Méndez",
                  firstTeacher.getBirthDate(),
                  firstTeacher.getBirthCity(),
                  firstTeacher.getNationalityCountry());
              final var secondTeacher =
                  persist(InstitutionalTestData.person(institution, "00020202"));
              final var emptyTeacher =
                  persist(InstitutionalTestData.person(institution, "00020203"));
              final var shared = groupClass(guitar, firstTeacher, "Cátedra compartida");
              persist(CourseClassTeacher.create(institution, shared, secondTeacher));
              final var extra =
                  groupClass(
                      guitar,
                      firstTeacher,
                      "Cátedra adicional",
                      requireNonNull(guitar.getInstrument()),
                      21);
              final var empty = persist(CourseClass.create(institution, shared.getCourse(), 2));
              persist(CourseClassTeacher.create(institution, empty, emptyTeacher));
              final var foreign = groupClass(violin, firstTeacher, "Cátedra fuera de alcance");
              final var monday =
                  persist(CourseClassDay.create(institution, shared, CourseDay.MONDAY, 8, null));
              final var schedule = range(monday, 9, 11);
              final var repeated = student(institution, "00020211");
              assign(enroll(repeated, shared), schedule, null);
              enroll(repeated, extra);
              enroll(student(institution, "00020212"), shared);
              enroll(student(institution, "00020213"), shared);
              enroll(student(institution, "00020214"), foreign);
              return new UUID[] {
                firstTeacher.getId(),
                secondTeacher.getId(),
                emptyTeacher.getId(),
                shared.getId(),
                empty.getId(),
                foreign.getId()
              };
            });
    final var grantId = grant(f.pathId(), PermissionCode.REPORT_TEACHERS_READ);
    final var page = PageRequest.of(0, 1);
    final var summary =
        new TeacherReportQuery(
            f.yearId(), f.pathId(), null, null, null, null, null, TeacherReportQuery.View.SUMMARY);
    final var ranking = teacherReports.teachers(f.institutionId(), summary, PageRequest.of(0, 20));

    assertThat(ranking.items())
        .filteredOn(row -> row.id().equals(fixture[0]) || row.id().equals(fixture[1]))
        .hasSize(2)
        .allSatisfy(row -> assertThat(row.count()).isEqualTo(3));
    assertThat(ranking.items())
        .filteredOn(row -> row.id().equals(fixture[2]))
        .singleElement()
        .satisfies(row -> assertThat(row.count()).isZero());
    final var search =
        new TeacherReportQuery(
            f.yearId(),
            f.pathId(),
            null,
            null,
            null,
            null,
            "alvaro",
            TeacherReportQuery.View.SUMMARY);
    assertThat(teacherReports.teachers(f.institutionId(), search, page).totalItems()).isEqualTo(1);
    final var details =
        new TeacherReportQuery(
            f.yearId(), null, fixture[0], null, null, null, null, TeacherReportQuery.View.CLASSES);
    final var classes = teacherReports.classes(f.institutionId(), details, page);
    assertThat(classes.totalItems()).isEqualTo(2);
    assertThat(classes.items()).hasSize(1);
    final var secondDetails =
        new TeacherReportQuery(
            f.yearId(), null, fixture[1], null, null, null, null, TeacherReportQuery.View.CLASSES);
    assertThat(teacherReports.classes(f.institutionId(), secondDetails, page).items())
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.id()).isEqualTo(fixture[3]);
              assertThat(row.studentCount()).isEqualTo(3);
              assertThat(row.teachers()).hasSize(2);
              assertThat(row.days())
                  .singleElement()
                  .satisfies(
                      day -> {
                        assertThat(day.dayOfWeek()).isEqualTo(CourseDay.MONDAY);
                        assertThat(day.schedules())
                            .singleElement()
                            .satisfies(
                                item -> assertThat(item.startTime()).isEqualTo(LocalTime.of(9, 0)));
                      });
            });
    final var emptyDetails =
        new TeacherReportQuery(
            f.yearId(), null, fixture[2], null, null, null, null, TeacherReportQuery.View.CLASSES);
    assertThat(teacherReports.classes(f.institutionId(), emptyDetails, page).items())
        .singleElement()
        .satisfies(row -> assertThat(row.studentCount()).isZero());
    final var roster =
        new TeacherReportQuery(
            f.yearId(),
            null,
            fixture[0],
            fixture[3],
            null,
            null,
            null,
            TeacherReportQuery.View.ROSTER);
    final var data =
        requireNonNull(teacherReports.roster(f.institutionId(), roster, page).getBody());
    assertThat(data.teacher().count()).isEqualTo(3);
    assertThat(data.enrollments().totalItems()).isEqualTo(3);
    assertThat(data.enrollments().items()).hasSize(1);
    assertThat(requireNonNull(data.selectedClass()).academicSpaceName())
        .startsWith("Cátedra compartida");
    final var unrelatedClass =
        new TeacherReportQuery(
            f.yearId(),
            null,
            fixture[0],
            fixture[4],
            null,
            null,
            null,
            TeacherReportQuery.View.ROSTER);
    final var foreignClass =
        new TeacherReportQuery(
            f.yearId(),
            null,
            fixture[0],
            fixture[5],
            null,
            null,
            null,
            TeacherReportQuery.View.ROSTER);
    assertThatThrownBy(() -> teacherReports.roster(f.institutionId(), unrelatedClass, page))
        .isInstanceOf(ScopedResourceNotFoundException.class);
    grant(f.cavPathId(), PermissionCode.REPORT_INSTRUMENTS_READ);
    assertThatThrownBy(() -> teacherReports.pdf(f.institutionId(), foreignClass))
        .isInstanceOf(ScopedResourceNotFoundException.class);

    assertThat(requireNonNull(teacherReports.pdf(f.institutionId(), search).getBody()).rows())
        .containsExactly(List.of("Álvaro Méndez", 3L));
    assertThat(requireNonNull(teacherReports.pdf(f.institutionId(), details).getBody()).rows())
        .hasSize(2);
    assertThat(requireNonNull(teacherReports.pdf(f.institutionId(), roster).getBody()).rows())
        .hasSize(3);
    try (final var workbook =
        WorkbookFactory.create(
            new ByteArrayInputStream(
                requireNonNull(teacherReports.xlsx(f.institutionId(), roster).getBody())))) {
      assertThat(workbook.getSheet("Resultados").getLastRowNum()).isEqualTo(3);
    }
    performWithCurrentAuth(
            get("/api/v1/institutions/{id}/academic-reports/teachers/roster", f.institutionId())
                .param("academicYearId", f.yearId().toString())
                .param("teacherId", fixture[0].toString())
                .param("classId", fixture[3].toString())
                .param("size", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enrollments.totalItems").value(3));
    revokeGrant(grantId);
    assertThatThrownBy(() -> teacherReports.xlsx(f.institutionId(), roster))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void summarizesHistoricalDemographicsAndFreezesTheExportPeriod() throws Exception {
    final var before = Instant.parse("2026-02-15T15:00:00Z");
    final var cutoff = Instant.parse("2026-06-10T15:00:00Z");
    final var later = Instant.parse("2026-07-15T15:00:00Z");
    new TransactionTemplate(transactions)
        .executeWithoutResult(
            ignored -> {
              final var year = em.find(AcademicYear.class, f.yearId());
              year.transitionTo(AcademicYearStatus.ACTIVE);
              final var guitar = classFor(f.guitarId());
              final var violin = classFor(f.violinId());
              final var shared = student(guitar.getInstitution(), "00020101");
              final var profile = shared.getPerson();
              profile.recordSex(RecordedSex.MALE);
              profile.updateIdentity(
                  profile.getFirstName(),
                  profile.getLastName(),
                  LocalDate.of(2017, 6, 10),
                  profile.getBirthCity(),
                  profile.getNationalityCountry());
              final var withdrawnAfter = enrollAt(shared, guitar, before);
              enrollAt(shared, violin, before);
              withdrawnAfter.withdraw(
                  CourseEnrollmentStatus.WITHDRAWN, later, null, "Baja posterior");
              persist(
                  CourseEnrollmentHistory.create(
                      guitar.getInstitution(),
                      withdrawnAfter,
                      CourseEnrollmentStatus.ENROLLED,
                      CourseEnrollmentStatus.WITHDRAWN,
                      AcademicEnrollmentStatus.IN_PROGRESS,
                      AcademicEnrollmentStatus.NOT_APPLICABLE,
                      "WITHDRAWAL",
                      null,
                      null,
                      later));
              final var adult = student(guitar.getInstitution(), "00020102");
              adult.getPerson().recordSex(RecordedSex.FEMALE);
              enrollAt(adult, violin, before);
              enrollAt(student(guitar.getInstitution(), "00020103"), guitar, later);
              final var withdrawnBefore =
                  enrollAt(student(guitar.getInstitution(), "00020104"), guitar, before);
              withdrawnBefore.withdraw(
                  CourseEnrollmentStatus.WITHDRAWN,
                  before.plusSeconds(3600),
                  null,
                  "Baja anterior");
            });
    final var grantId = grant(null, PermissionCode.REPORT_DEMOGRAPHICS_READ);
    grant(f.cavPathId(), PermissionCode.REPORT_INSTRUMENTS_READ);
    final var query =
        new DemographicReportQuery(f.yearId(), null, null, null, cutoff, "18-100,9-9");
    final var result = requireNonNull(demographics.report(f.institutionId(), query).getBody());

    assertThat(result.totalStudents()).isEqualTo(2);
    assertThat(result.ageRanges()).isEqualTo("9-9,18-100");
    assertThat(result.endDate()).isEqualTo(LocalDate.of(2026, 6, 10));
    assertThat(result.groups())
        .filteredOn(group -> group.title().equals("Edad"))
        .singleElement()
        .satisfies(
            group ->
                assertThat(group.counts())
                    .extracting(row -> row.label(), row -> row.students())
                    .containsExactly(tuple("9 años", 1L), tuple("18–100 años", 1L)));
    assertThat(result.groups())
        .filteredOn(group -> group.title().equals("Sexo registrado"))
        .singleElement()
        .satisfies(
            group ->
                assertThat(group.counts())
                    .extracting(row -> row.label(), row -> row.students())
                    .containsExactly(tuple("Hombre", 1L), tuple("Mujer", 1L)));
    assertThat(result.groups())
        .filteredOn(group -> group.title().equals("Secundario completo"))
        .singleElement()
        .satisfies(
            group ->
                assertThat(group.counts())
                    .extracting(row -> row.label(), row -> row.students())
                    .containsExactly(tuple("No informado", 2L)));

    final var pathQuery =
        new DemographicReportQuery(f.yearId(), f.pathId(), null, null, cutoff, "10-18");
    final var byPath = requireNonNull(demographics.report(f.institutionId(), pathQuery).getBody());
    assertThat(byPath.totalStudents()).isEqualTo(1);
    assertThat(byPath.groups())
        .filteredOn(group -> group.title().equals("Edad"))
        .singleElement()
        .satisfies(
            group ->
                assertThat(group.counts())
                    .extracting(row -> row.label(), row -> row.students())
                    .contains(tuple("Fuera de los rangos", 1L)));
    final var overlap =
        new DemographicReportQuery(f.yearId(), null, null, null, cutoff, "8-11,11-17");
    assertThatThrownBy(() -> demographics.report(f.institutionId(), overlap))
        .isInstanceOf(DemographicReportException.class);
    final var pdf = requireNonNull(demographics.pdf(f.institutionId(), query).getBody());
    assertThat(pdf.rows()).contains(List.of("Edad", "9 años", 1L));
    try (final var workbook =
        WorkbookFactory.create(
            new ByteArrayInputStream(
                requireNonNull(demographics.xlsx(f.institutionId(), query).getBody())))) {
      assertThat(workbook.getSheet("Resultados").getLastRowNum()).isEqualTo(pdf.rows().size());
    }

    performWithCurrentAuth(
            get("/api/v1/institutions/{id}/academic-reports/demographics", f.institutionId())
                .param("academicYearId", f.yearId().toString())
                .param("ageRanges", "9-9")
                .param("asOf", cutoff.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalStudents").value(2));
    revokeGrant(grantId);
    assertThatThrownBy(() -> demographics.xlsx(f.institutionId(), query))
        .isInstanceOf(AccessDeniedException.class);
    grant(f.pathId(), PermissionCode.REPORT_DEMOGRAPHICS_READ);
    assertThat(
            requireNonNull(demographics.report(f.institutionId(), query).getBody()).totalStudents())
        .isEqualTo(1);
    final var denied =
        new DemographicReportQuery(f.yearId(), f.cavPathId(), null, null, cutoff, null);
    assertThatThrownBy(() -> demographics.pdf(f.institutionId(), denied))
        .isInstanceOf(TrainingPathNotFoundException.class);
  }

  @Test
  void usesEndOfClosedCycleAndSecondaryEvidenceFromTheFilteredPath() {
    final var at = Instant.parse("2026-06-10T15:00:00Z");
    final var levelId =
        tx(
            () -> {
              final var year = em.find(AcademicYear.class, f.yearId());
              year.transitionTo(AcademicYearStatus.ACTIVE);
              final var course = offeredCourse(f.guitarId());
              final var institution = course.getInstitution();
              final var plan = course.getStudyPlan();
              final var level = persist(AcademicLevel.create(plan, "Segundo año", 2, null));
              final var space =
                  persist(
                      StudyPlanSpace.create(
                          institution,
                          plan,
                          course.getAcademicSpace(),
                          level,
                          RequirementType.REQUIRED,
                          20,
                          ApprovalMode.PROMOTION));
              em.flush();
              final var offered =
                  persist(
                      Course.create(
                          institution, space, year, requireNonNull(course.getInstrument())));
              final var group = persist(CourseClass.create(institution, offered, 1));
              final var student = student(institution, "00020105");
              enrollAt(student, group, at);
              final var application =
                  EnrollmentApplication.createForTrainingPath(
                      institution, student.getPerson(), plan.getTrainingPath(), year);
              application.setEducationBackground(
                  ApplicantEducationBackground.builder().secondaryCompleted(false).build());
              application.submit();
              application.approve(at.minusSeconds(3600), null);
              persist(application);
              final var unrelated =
                  EnrollmentApplication.createForTrainingPath(
                      institution,
                      student.getPerson(),
                      em.find(TrainingPath.class, f.cavPathId()),
                      year);
              unrelated.setEducationBackground(
                  ApplicantEducationBackground.builder().secondaryCompleted(true).build());
              unrelated.submit();
              unrelated.approve(at.plusSeconds(3600), null);
              persist(unrelated);
              year.transitionTo(AcademicYearStatus.CLOSED);
              return level.getId();
            });
    grant(f.pathId(), PermissionCode.REPORT_DEMOGRAPHICS_READ);
    final var query = new DemographicReportQuery(f.yearId(), null, levelId, null, null, "18-100");
    final var result = requireNonNull(demographics.report(f.institutionId(), query).getBody());

    assertThat(result.totalStudents()).isEqualTo(1);
    assertThat(result.endDate()).isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(result.groups())
        .filteredOn(group -> group.title().equals("Nivel"))
        .singleElement()
        .satisfies(
            group ->
                assertThat(group.counts())
                    .extracting(row -> row.label())
                    .containsExactly("Segundo año"));
    assertThat(result.groups())
        .filteredOn(group -> group.title().equals("Secundario completo"))
        .singleElement()
        .satisfies(
            group ->
                assertThat(group.counts()).extracting(row -> row.label()).containsExactly("No"));
    assertThat(
            demographics
                .levels(
                    f.institutionId(), f.yearId(), f.pathId(), null, null, PageRequest.of(0, 10))
                .items())
        .singleElement()
        .satisfies(level -> assertThat(level.id()).isEqualTo(levelId));
  }

  @Test
  void keepsHistoricalAchievementsAndScopesTheStudentSearchAndDownloads() throws Exception {
    final var ids =
        tx(
            () -> {
              final var institution = em.find(Institution.class, f.institutionId());
              final var guitar = classFor(f.guitarId());
              final var violin = classFor(f.violinId());
              final var earlier = year(institution, 2025);
              final var olderClass =
                  courseClass(
                      guitar.getCourse().getStudyPlanSpace(),
                      earlier,
                      requireNonNull(guitar.getCourse().getInstrument()),
                      em.createQuery(
                              "SELECT p FROM Person p WHERE p.institution.id = :institution AND p.documentNumber = '00020002'",
                              Person.class)
                          .setParameter("institution", f.institutionId())
                          .getSingleResult());
              final var both = student(institution, "00020401");
              final var empty = student(institution, "00020402");
              final var otherOnly = student(institution, "00020403");
              finish(both, olderClass, AcademicEnrollmentStatus.PROMOTED);
              finish(both, guitar, AcademicEnrollmentStatus.FAILED);
              finish(both, violin, AcademicEnrollmentStatus.PASSED);
              enroll(empty, guitar);
              finish(otherOnly, violin, AcademicEnrollmentStatus.PASSED);
              return new UUID[] {
                both.getId(),
                empty.getId(),
                otherOnly.getId(),
                earlier.getId(),
                guitar.getCourse().getStudyPlanSpace().getStudyPlan().getId()
              };
            });
    final var grantId = grant(f.pathId(), PermissionCode.REPORT_STUDENT_HISTORY_READ);
    grant(f.cavPathId(), PermissionCode.REPORT_TEACHERS_READ);
    final var page = PageRequest.of(0, 1);
    final var institution = f.institutionId();
    final var query = new StudentHistoryQuery(ids[0], null, null, null, null, null);
    assertThat(
            requireNonNull(studentHistory.students(institution, "0002040", page).getBody())
                .totalItems())
        .isEqualTo(2);
    assertThat(
            requireNonNull(
                    studentHistory.students(institution, "0002040", PageRequest.of(1, 1)).getBody())
                .items())
        .singleElement()
        .satisfies(row -> assertThat(row.id()).isIn(ids[0], ids[1]));
    assertThat(
            requireNonNull(studentHistory.students(institution, "00020403", page).getBody())
                .items())
        .isEmpty();

    performWithCurrentAuth(
            get("/api/v1/institutions/{id}/academic-reports/student-history", institution)
                .param("studentId", ids[0].toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.student.fileNumber").value("00020401"))
        .andExpect(jsonPath("$.achievements.totalItems").value(1))
        .andExpect(jsonPath("$.achievements.items[0].spaceName").value("Guitarra"))
        .andExpect(jsonPath("$.achievements.items[0].academicYear").value(2025))
        .andExpect(jsonPath("$.achievements.items[0].academicStatus").value("PROMOTED"));

    final var emptyQuery = new StudentHistoryQuery(ids[1], null, null, null, null, null);
    assertThat(
            requireNonNull(studentHistory.report(institution, emptyQuery, page).getBody())
                .achievements()
                .items())
        .isEmpty();
    final var foreignQuery = new StudentHistoryQuery(ids[2], null, null, null, null, null);
    assertThatThrownBy(() -> studentHistory.report(institution, foreignQuery, page))
        .isInstanceOf(ScopedResourceNotFoundException.class);
    final var foreignPath = new StudentHistoryQuery(ids[0], f.cavPathId(), null, null, null, null);
    assertThatThrownBy(() -> studentHistory.xlsx(institution, foreignPath))
        .isInstanceOf(TrainingPathNotFoundException.class);

    assertThat(
            requireNonNull(
                    studentHistory
                        .options(institution, query, Kind.YEAR, null, null, page)
                        .getBody())
                .totalItems())
        .isEqualTo(2);
    assertThat(
            requireNonNull(
                    studentHistory
                        .options(institution, query, Kind.PATH, null, null, page)
                        .getBody())
                .items())
        .singleElement()
        .satisfies(row -> assertThat(row.id()).isEqualTo(f.pathId()));
    final var later = new StudentHistoryQuery(ids[0], f.pathId(), ids[4], null, f.yearId(), null);
    assertThat(
            requireNonNull(studentHistory.report(institution, later, page).getBody())
                .achievements()
                .items())
        .isEmpty();
    final var filtered =
        new StudentHistoryQuery(
            ids[0], f.pathId(), ids[4], null, ids[3], AcademicEnrollmentStatus.PROMOTED);
    final var pdf = requireNonNull(studentHistory.pdf(institution, filtered).getBody());
    assertThat(pdf.rows())
        .singleElement()
        .satisfies(row -> assertThat(row).contains("Guitarra", 2025, "Promocionado"));
    try (final var workbook =
        WorkbookFactory.create(
            new ByteArrayInputStream(
                requireNonNull(studentHistory.xlsx(institution, filtered).getBody())))) {
      final var rows = workbook.getSheet("Resultados");
      assertThat(rows.getLastRowNum()).isEqualTo(1);
      assertThat(rows.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Guitarra");
      assertThat(rows.getRow(1).getCell(4).getNumericCellValue()).isEqualTo(2025);
      assertThat(rows.getRow(1).getCell(5).getStringCellValue()).isEqualTo("Promocionado");
    }

    final var institutionGrant = grant(null, PermissionCode.REPORT_STUDENT_HISTORY_READ);
    assertThat(
            requireNonNull(studentHistory.report(institution, query, page).getBody())
                .achievements()
                .totalItems())
        .isEqualTo(2);
    revokeGrant(institutionGrant);
    revokeGrant(grantId);
    assertThatThrownBy(() -> studentHistory.pdf(institution, query))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> studentHistory.students(institution, null, page))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void reportsDistinctApplicationsWithScopedCourseAssociationsAndExplicitConsent()
      throws Exception {
    final var ids =
        tx(
            () -> {
              final var guitar = offeredCourse(f.guitarId());
              final var institution = guitar.getInstitution();
              final var plan = guitar.getStudyPlan();
              final var year = guitar.getAcademicYear();
              year.transitionTo(AcademicYearStatus.ACTIVE);
              final var level = persist(AcademicLevel.create(plan, "Nivel de prueba", 3, null));
              final var placement =
                  persist(
                      StudyPlanSpace.create(
                          institution,
                          plan,
                          space(institution, "Lectura"),
                          level,
                          RequirementType.REQUIRED,
                          11,
                          ApprovalMode.PROMOTION));
              final var offered =
                  persist(
                      Course.create(
                          institution, placement, year, requireNonNull(guitar.getInstrument())));
              final var otherPlacement =
                  persist(
                      StudyPlanSpace.create(
                          institution,
                          plan,
                          space(institution, "Armonía"),
                          null,
                          RequirementType.REQUIRED,
                          12,
                          ApprovalMode.PROMOTION));
              final var harmony =
                  persist(
                      Course.create(
                          institution,
                          otherPlacement,
                          year,
                          requireNonNull(guitar.getInstrument())));
              final var applicant =
                  persist(
                      InstitutionalTestData.person(
                          institution, "00020501", LocalDate.of(2008, 6, 10)));
              applicant.recordSex(RecordedSex.FEMALE);
              final var period = reportApplicationPeriod(plan, year, level);
              final var form =
                  persist(EnrollmentForm.create(institution, "Inscripción versionada de prueba"));
              final var sections =
                  new ArrayList<>(EnrollmentFormBaseDefinition.create().sections());
              sections.add(
                  new EnrollmentFormDefinition.Section(
                      UUID.randomUUID(),
                      "Autorización",
                      EnrollmentFormNativeBlock.MEDIA_CONSENT_V1,
                      List.of()));
              final var version =
                  persist(
                      EnrollmentFormVersion.draft(
                          form, 1, new EnrollmentFormDefinition(sections, List.of())));
              em.flush();
              version.publish(Instant.parse("2026-02-01T15:00:00Z"), version.getRevision());
              em.flush();

              final var first =
                  EnrollmentApplication.createForTrainingPath(
                      institution, applicant, plan.getTrainingPath(), year, period);
              first.bindFormVersion(version);
              first.setEducationBackground(
                  ApplicantEducationBackground.builder().secondaryCompleted(false).build());
              first.setPreference(
                  ApplicantPreference.builder()
                      .preferredShift("Mañana")
                      .mediaConsent(false)
                      .build());
              persist(first);
              for (final var course : List.of(guitar, offered, harmony)) {
                final var selection =
                    persist(EnrollmentApplicationCourse.create(institution, first, course, null));
                first.addCourseSelection(selection);
              }
              em.flush();
              first.submit();
              recordReportSubmission(first, "2026-02-10T15:00:00Z");

              final var other =
                  persist(
                      EnrollmentApplication.createForTrainingPath(
                          institution,
                          applicant,
                          em.find(TrainingPath.class, f.cavPathId()),
                          year));
              other.setPreference(
                  ApplicantPreference.builder()
                      .preferredShift("Tarde")
                      .allowsImageUse(true)
                      .build());
              other.submit();
              recordReportSubmission(other, "2026-02-11T15:00:00Z");

              persist(
                  EnrollmentApplication.createForTrainingPath(
                      institution,
                      persist(InstitutionalTestData.person(institution, "00020502")),
                      plan.getTrainingPath(),
                      year));
              final var late =
                  persist(
                      EnrollmentApplication.createForTrainingPath(
                          institution,
                          persist(InstitutionalTestData.person(institution, "00020503")),
                          plan.getTrainingPath(),
                          year));
              late.submit();
              recordReportSubmission(late, "2026-06-11T15:00:00Z");
              return new UUID[] {first.getId(), other.getId(), level.getId()};
            });

    grant(f.cavPathId(), PermissionCode.REPORT_TEACHERS_READ);
    final var restricted = grant(f.pathId(), PermissionCode.REPORT_APPLICATIONS_READ);
    final var cutoff = Instant.parse("2026-06-10T15:00:00Z");
    final var query = new ApplicationReportQuery(f.yearId(), null, null, null, cutoff);
    final var page = PageRequest.of(0, 10);
    final var result =
        requireNonNull(applicationReports.report(f.institutionId(), query, page).getBody());
    assertThat(result.ageDate()).isEqualTo(LocalDate.of(2026, 6, 10));
    assertThat(result.applications().items())
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.id()).isEqualTo(ids[0]);
              assertThat(row.age()).isEqualTo(18);
              assertThat(row.documentNumber()).isEqualTo("00020501");
              assertThat(row.mediaConsent()).isFalse();
              assertThat(row.secondaryCompleted()).isFalse();
              assertThat(row.preferredShift()).isEqualTo("Mañana");
              assertThat(row.associations()).hasSize(3);
              assertThat(row.associations())
                  .anyMatch(
                      space ->
                          "Nivel de prueba".equals(space.levelName())
                              && space.spaceName().equals("Lectura"));
            });
    final var filtered =
        new ApplicationReportQuery(
            f.yearId(), f.pathId(), ids[2], EnrollmentApplicationStatus.SUBMITTED, cutoff);
    assertThat(
            requireNonNull(applicationReports.report(f.institutionId(), filtered, page).getBody())
                .applications()
                .items()
                .getFirst()
                .associations())
        .hasSize(3);
    assertThat(
            requireNonNull(
                    applicationReports
                        .levels(f.institutionId(), query, ids[2], "nivel", page)
                        .getBody())
                .items())
        .singleElement()
        .satisfies(level -> assertThat(level.id()).isEqualTo(ids[2]));
    final var absent =
        new ApplicationReportQuery(
            f.yearId(), f.pathId(), null, EnrollmentApplicationStatus.REJECTED, cutoff);
    assertThat(
            requireNonNull(applicationReports.report(f.institutionId(), absent, page).getBody())
                .applications()
                .items())
        .isEmpty();
    final var previous =
        new ApplicationReportQuery(f.yearId(), null, null, null, cutoff.minusSeconds(86400));
    assertThat(
            requireNonNull(applicationReports.report(f.institutionId(), previous, page).getBody())
                .applications()
                .items()
                .getFirst()
                .age())
        .isEqualTo(17);

    final var pdf = requireNonNull(applicationReports.pdf(f.institutionId(), filtered).getBody());
    assertThat(pdf.rows())
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.toString())
                  .contains("Edad: 18", "Imagen y voz: No", "Lectura", "Armonía", "Guitarra");
            });
    try (final var workbook =
        WorkbookFactory.create(
            new ByteArrayInputStream(
                requireNonNull(applicationReports.xlsx(f.institutionId(), filtered).getBody())))) {
      final var rows = workbook.getSheet("Resultados");
      assertThat(rows.getLastRowNum()).isEqualTo(1);
      assertThat(rows.getRow(1).getCell(2).getStringCellValue()).isEqualTo("00020501");
      assertThat(rows.getRow(1).getCell(3).getNumericCellValue()).isEqualTo(18);
      assertThat(rows.getRow(1).getCell(8).getStringCellValue())
          .contains("Lectura", "Armonía", "Guitarra", "\n\n");
      assertThat(rows.getRow(1).getCell(10).getStringCellValue()).isEqualTo("No");
    }
    performWithCurrentAuth(
            get("/api/v1/institutions/{id}/academic-reports/applications", f.institutionId())
                .param("academicYearId", f.yearId().toString())
                .param("asOf", cutoff.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.applications.totalItems").value(1));
    assertThat(yearOptions(PermissionCode.REPORT_APPLICATIONS_READ, null, page).items())
        .extracting(option -> option.id())
        .contains(f.yearId());
    assertThatThrownBy(
            () ->
                applicationReports.xlsx(
                    f.institutionId(),
                    new ApplicationReportQuery(f.yearId(), f.cavPathId(), null, null, cutoff)))
        .isInstanceOf(TrainingPathNotFoundException.class);

    final var institutionGrant = grant(null, PermissionCode.REPORT_APPLICATIONS_READ);
    final var all =
        requireNonNull(applicationReports.report(f.institutionId(), query, page).getBody())
            .applications();
    assertThat(all.items()).extracting(row -> row.id()).containsExactlyInAnyOrder(ids[0], ids[1]);
    assertThat(all.items())
        .filteredOn(row -> row.id().equals(ids[1]))
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.mediaConsent()).isNull();
              assertThat(row.secondaryCompleted()).isNull();
              assertThat(row.preferredShift()).isEqualTo("Tarde");
            });
    revokeGrant(institutionGrant);
    revokeGrant(restricted);
    assertThatThrownBy(() -> applicationReports.pdf(f.institutionId(), query))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void includesApplicationsSubmittedOutsideTheCycleDates() {
    final var ids =
        tx(
            () -> {
              final var year = midYearCycle();
              final var guitar = offeredCourse(f.guitarId());
              final var level =
                  persist(AcademicLevel.create(guitar.getStudyPlan(), "Nivel 1", 1, null));
              final var institution = guitar.getInstitution();
              final var placement =
                  placement(guitar.getStudyPlan(), space(institution, "Lectura"), level, 11);
              final var course =
                  persist(
                      Course.create(
                          institution, placement, year, requireNonNull(guitar.getInstrument())));
              final var period = reportApplicationPeriod(guitar.getStudyPlan(), year, level);
              final var early =
                  submittedApplication(course, period, "00020601", "2026-02-10T15:00:00Z");
              final var late =
                  submittedApplication(course, period, "00020602", "2026-07-10T15:00:00Z");
              return new UUID[] {early, late, level.getId()};
            });
    grant(null, PermissionCode.REPORT_APPLICATIONS_READ);
    final var page = PageRequest.of(0, 10);
    final var beforeStart =
        new ApplicationReportQuery(
            f.yearId(), null, ids[2], null, Instant.parse("2026-02-20T15:00:00Z"));
    final var afterEnd =
        new ApplicationReportQuery(
            f.yearId(), null, ids[2], null, Instant.parse("2026-08-01T15:00:00Z"));

    final var early =
        requireNonNull(applicationReports.report(f.institutionId(), beforeStart, page).getBody());
    assertThat(early.applications().items()).extracting(row -> row.id()).containsExactly(ids[0]);
    assertThat(early.ageDate()).isEqualTo(LocalDate.of(2026, 2, 20));
    assertThat(early.level()).isEqualTo("Nivel 1 · Plan Profesorado");
    assertThat(
            requireNonNull(applicationReports.report(f.institutionId(), afterEnd, page).getBody())
                .applications()
                .items())
        .extracting(row -> row.id())
        .containsExactlyInAnyOrder(ids[0], ids[1]);
    assertThat(
            requireNonNull(
                    applicationReports
                        .levels(f.institutionId(), beforeStart, null, null, page)
                        .getBody())
                .items())
        .extracting(level -> level.name())
        .containsExactly(early.level());
    final var pdf = requireNonNull(applicationReports.pdf(f.institutionId(), afterEnd).getBody());
    assertThat(pdf.rows()).hasSize(2);
    assertThat(pdf.report().filters())
        .containsEntry("Nivel", early.level())
        .doesNotContainKey("Desde");
  }

  @Test
  void countsStudentsEnrolledBeforeTheCycleStarts() {
    new TransactionTemplate(transactions)
        .executeWithoutResult(
            ignored -> {
              midYearCycle();
              final var guitar = classFor(f.guitarId());
              enrollAt(
                  student(guitar.getInstitution(), "00020603"),
                  guitar,
                  Instant.parse("2026-02-10T15:00:00Z"));
            });
    grant(null, PermissionCode.REPORT_DEMOGRAPHICS_READ);
    final var beforeStart = demographicsAt("2026-02-20T15:00:00Z");
    final var duringCycle = demographicsAt("2026-04-10T15:00:00Z");

    for (final var query : List.of(beforeStart, duringCycle)) {
      assertThat(
              requireNonNull(demographics.report(f.institutionId(), query).getBody())
                  .totalStudents())
          .isEqualTo(1);
      assertThat(
              requireNonNull(demographics.pdf(f.institutionId(), query).getBody())
                  .report()
                  .filters())
          .containsKey("Hasta")
          .doesNotContainKey("Desde");
    }
  }

  @Test
  void distinguishesLevelsThatShareTheirNameAcrossPlanVersions() {
    final var studentId =
        tx(
            () -> {
              final var year = midYearCycle();
              final var guitar = offeredCourse(f.guitarId());
              final var plan = guitar.getStudyPlan();
              final var instrument = requireNonNull(guitar.getInstrument());
              final var institution = plan.getInstitution();
              final var second =
                  persist(
                      StudyPlan.createVersion(
                          plan, "Plan Profesorado", LocalDate.of(2026, 1, 1), null, 2));
              second.activate();
              final var teacher = persist(InstitutionalTestData.person(institution, "00020604"));
              final var student = student(institution, "00020605");
              for (final var version : List.of(plan, second)) {
                final var level = persist(AcademicLevel.create(version, "Nivel 1", 1, null));
                final var space = space(institution, "Lectura " + version.getVersionNumber());
                final var courseClass =
                    courseClass(placement(version, space, level, 11), year, instrument, teacher);
                finish(student, courseClass, AcademicEnrollmentStatus.PASSED);
              }
              return student.getId();
            });
    grant(
        null,
        PermissionCode.REPORT_DEMOGRAPHICS_READ,
        PermissionCode.REPORT_STUDENT_HISTORY_READ,
        PermissionCode.REPORT_SPACE_RESULTS_READ);
    final var page = PageRequest.of(0, 10);
    final var expected =
        List.of("Nivel 1 · Plan Profesorado", "Nivel 1 · Versión 2 · Plan Profesorado");

    final var demographicLevels =
        demographics.levels(f.institutionId(), f.yearId(), null, null, null, page).items();
    assertThat(demographicLevels)
        .extracting(option -> option.name())
        .containsExactlyInAnyOrderElementsOf(expected);
    final var selected = demographicLevels.getFirst();
    final var query = new DemographicReportQuery(f.yearId(), null, selected.id(), null, null, null);
    assertThat(requireNonNull(demographics.report(f.institutionId(), query).getBody()).level())
        .isEqualTo(selected.name());

    final var history = new StudentHistoryQuery(studentId, null, null, null, null, null);
    assertThat(
            requireNonNull(
                    studentHistory
                        .options(f.institutionId(), history, Kind.LEVEL, null, null, page)
                        .getBody())
                .items())
        .extracting(option -> option.name())
        .containsExactlyElementsOf(expected);

    final var results = new SpaceResultQuery(f.yearId(), null, null, null, null, null, null);
    assertThat(spaceReports.levels(f.institutionId(), results, page).items())
        .extracting(option -> option.name())
        .containsExactlyInAnyOrderElementsOf(expected);
    final var byLevel =
        new SpaceResultQuery(f.yearId(), null, null, selected.id(), null, null, null);
    assertThat(
            requireNonNull(spaceReports.pdf(f.institutionId(), byLevel).getBody())
                .report()
                .filters())
        .containsEntry("Nivel", selected.name());
  }

  @Test
  void ignoresTheRequestedSortInTheStudentHistory() throws Exception {
    final var studentId =
        tx(
            () -> {
              final var guitar = classFor(f.guitarId());
              final var student = student(guitar.getInstitution(), "00020606");
              finish(student, guitar, AcademicEnrollmentStatus.PASSED);
              return student.getId();
            });
    grant(null, PermissionCode.REPORT_STUDENT_HISTORY_READ);
    final var root = "/api/v1/institutions/{id}/academic-reports/student-history";

    for (final var path : List.of(root, root + "/students", root + "/options")) {
      performWithCurrentAuth(
              get(path, f.institutionId())
                  .param("studentId", studentId.toString())
                  .param("kind", "PLAN")
                  .param("sort", "foo"))
          .andExpect(status().isOk());
    }
  }

  private AcademicYear midYearCycle() {
    final var year = em.find(AcademicYear.class, f.yearId());
    year.update(
        YEAR, LocalDate.of(YEAR, 3, 1), LocalDate.of(YEAR, 6, 30), LocalDate.of(YEAR, 1, 1));
    year.transitionTo(AcademicYearStatus.ACTIVE);
    em.flush();
    return year;
  }

  private UUID submittedApplication(
      final Course course,
      final EnrollmentPeriod period,
      final String document,
      final String submittedAt) {
    final var institution = course.getInstitution();
    final var application =
        persist(
            EnrollmentApplication.createForTrainingPath(
                institution,
                persist(InstitutionalTestData.person(institution, document)),
                course.getStudyPlan().getTrainingPath(),
                course.getAcademicYear(),
                period));
    application.addCourseSelection(
        persist(EnrollmentApplicationCourse.create(institution, application, course, null)));
    application.submit();
    recordReportSubmission(application, submittedAt);
    return application.getId();
  }

  private DemographicReportQuery demographicsAt(final String cutoff) {
    return new DemographicReportQuery(f.yearId(), null, null, null, Instant.parse(cutoff), null);
  }

  private EnrollmentPeriod reportApplicationPeriod(
      final StudyPlan plan, final AcademicYear year, final AcademicLevel level) {
    final var now = Instant.now();
    final var period =
        persist(
            EnrollmentPeriod.builder()
                .institution(plan.getInstitution())
                .academicYear(year)
                .name("Inscripciones detalladas")
                .startDate(now.minusSeconds(3600))
                .endDate(now.plusSeconds(3600))
                .status(EnrollmentPeriodStatus.OPEN)
                .build());
    em.flush();
    period.markScopeConfigured();
    final var offering = EnrollmentPeriodOffering.create(period, plan);
    offering.selectLevels(List.of(level), true);
    period.getOfferings().add(offering);
    persist(offering);
    em.flush();
    return period;
  }

  private void recordReportSubmission(
      final EnrollmentApplication application, final String instant) {
    em.flush();
    jdbcTemplate.update(
        "INSERT INTO enrollment_admission_history(id,application_id,status,occurred_at,account_type) VALUES (?,?, 'SUBMITTED', ?, 'INSTITUTION')",
        UUID.randomUUID(),
        application.getId(),
        java.sql.Timestamp.from(Instant.parse(instant)));
  }

  private CourseClass classFor(final UUID instrument) {
    return em.createQuery(
            "SELECT c FROM CourseClass c WHERE c.course.instrument.id = :instrument",
            CourseClass.class)
        .setParameter("instrument", instrument)
        .getSingleResult();
  }

  private CourseEnrollment enrollAt(
      final Student student, final CourseClass courseClass, final Instant instant) {
    return persist(
        CourseEnrollment.create(
            courseClass.getInstitution(),
            student,
            courseClass.getCourse(),
            courseClass,
            CourseEnrollmentSource.MANUAL,
            null,
            instant));
  }

  @Test
  void exportsAllMatchingInstrumentsInTheScreenOrderAndRechecksRevocation() throws IOException {
    new TransactionTemplate(transactions)
        .executeWithoutResult(
            ignored -> {
              final var institution = em.find(Institution.class, f.institutionId());
              for (int index = 1; index <= 134; index++) {
                final var name = index <= 34 ? "=Árpa %02d" : "Bajo %03d";
                instrument(institution, String.format(Locale.ROOT, name, index));
              }
            });
    final var assignment = grant(null, PermissionCode.REPORT_INSTRUMENTS_READ);
    grant(f.cavPathId(), PermissionCode.REPORT_TEACHERS_READ);
    final var summary =
        new InstrumentExportQuery(f.yearId(), null, null, "árpa", null, null, null, View.SUMMARY);
    final var expected =
        IntStream.range(0, 4)
            .mapToObj(
                page ->
                    controller
                        .instruments(
                            f.institutionId(),
                            f.yearId(),
                            null,
                            null,
                            "árpa",
                            PageRequest.of(page, 10))
                        .items())
            .flatMap(items -> items.stream())
            .map(row -> row.instrumentName())
            .toList();
    final var pdf = requireNonNull(export.pdfData(f.institutionId(), summary).getBody());

    assertThat(expected).hasSize(34);
    assertThat(pdf.report().totalRows()).isEqualTo(34);
    assertThat(pdf.report().filters()).containsEntry("Búsqueda", "árpa");
    assertThat(pdf.report().columns())
        .containsExactly("Instrumento", "Estudiantes en curso", "Total del ciclo");
    assertThat(pdf.rows().stream().map(row -> row.getFirst())).containsExactlyElementsOf(expected);
    final var attachment = export.xlsx(f.institutionId(), summary);
    assertThat(attachment.getHeaders().getContentDisposition().getFilename())
        .isEqualTo("instrumentos-2026.xlsx");
    try (final var workbook =
        WorkbookFactory.create(new ByteArrayInputStream(requireNonNull(attachment.getBody())))) {
      final var sheet = workbook.getSheet("Resultados");
      assertThat(sheet.getLastRowNum()).isEqualTo(34);
      assertThat(sheet.getRow(1).getCell(0).getCellType()).isEqualTo(CellType.STRING);
      assertThat(sheet.getRow(1).getCell(1).getCellType()).isEqualTo(CellType.NUMERIC);
      assertThat(workbook.getSheet("Consulta").getRow(1).getCell(1))
          .satisfies(cell -> assertThat(DateUtil.isCellDateFormatted(cell)).isTrue());
      for (int index = 0; index < expected.size(); index++) {
        assertThat(sheet.getRow(index + 1).getCell(0).getStringCellValue())
            .isEqualTo(expected.get(index));
      }
    }
    final var unfiltered =
        new InstrumentExportQuery(f.yearId(), null, null, null, null, null, null, View.SUMMARY);
    final var screenTotal =
        controller
            .instruments(f.institutionId(), f.yearId(), null, null, null, PageRequest.of(0, 10))
            .totalItems();
    final var yearly = requireNonNull(export.pdfData(f.institutionId(), unfiltered).getBody());
    assertThat(screenTotal).isGreaterThan(100);
    assertThat(yearly.rows()).hasSize(Math.toIntExact(screenTotal));
    try (final var workbook =
        WorkbookFactory.create(
            new ByteArrayInputStream(
                requireNonNull(export.xlsx(f.institutionId(), unfiltered).getBody())))) {
      assertThat(workbook.getSheet("Resultados").getLastRowNum())
          .isEqualTo(Math.toIntExact(screenTotal));
    }

    revokeGrant(assignment);
    assertThatThrownBy(() -> export.pdfData(f.institutionId(), summary))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> export.xlsx(f.institutionId(), summary))
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void exportsScopedClassAndRosterWithFiltersAndEmptyResults() throws Exception {
    grant(f.pathId(), PermissionCode.REPORT_INSTRUMENTS_READ);
    final var classId =
        controller
            .instrumentClasses(
                f.institutionId(), f.guitarId(), f.yearId(), f.pathId(), PageRequest.of(0, 10))
            .items()
            .getFirst()
            .id();
    final var classes =
        new InstrumentExportQuery(
            f.yearId(), f.pathId(), f.guitarId(), null, null, null, null, View.CLASSES);
    final var detail = requireNonNull(export.pdfData(f.institutionId(), classes).getBody());
    assertThat(detail.rows())
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.getFirst().toString()).startsWith("Guitarra\n");
              assertThat(row.get(1)).isEqualTo("1");
              assertThat(row.get(3)).isEqualTo(2L);
            });
    assertThat(detail.report().columns())
        .containsExactly("Curso", "Clase", "Docentes", "Estudiantes", "Horarios", "Cupos vacantes");
    assertThat(detail.report().filters())
        .doesNotContainKeys("Estudiantes únicos del ciclo", "Oferta");
    final var roster =
        new InstrumentExportQuery(
            f.yearId(),
            f.pathId(),
            f.guitarId(),
            null,
            classId,
            CourseEnrollmentStatus.COMPLETED,
            AcademicEnrollmentStatus.PASSED,
            View.ROSTER);
    final var pdf = requireNonNull(export.pdfData(f.institutionId(), roster).getBody());
    assertThat(pdf.report().filters())
        .containsEntry("Clase", "Guitarra · Clase 1")
        .containsEntry("Resultado", "Aprobado");
    assertThat(pdf.rows())
        .singleElement()
        .satisfies(row -> assertThat(row.getLast()).isEqualTo("Aprobado"));
    performWithCurrentAuth(
            get(
                    "/api/v1/institutions/{id}/academic-reports/instruments/export/pdf-data",
                    f.institutionId())
                .param("academicYearId", f.yearId().toString())
                .param("trainingPathId", f.pathId().toString())
                .param("instrumentId", f.guitarId().toString())
                .param("classId", classId.toString())
                .param("status", "COMPLETED")
                .param("academicStatus", "PASSED")
                .param("view", "ROSTER")
                .param("page", "3"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.report.totalRows").value(1))
        .andExpect(jsonPath("$.report.cutoffUtc").isString())
        .andExpect(jsonPath("$.report.filters['Inicio del ciclo']").value("2026-01-01"))
        .andExpect(jsonPath("$.rows[0][5]").value("Aprobado"));
    final var rosterFile = requireNonNull(export.xlsx(f.institutionId(), roster).getBody());
    try (final var workbook = WorkbookFactory.create(new ByteArrayInputStream(rosterFile))) {
      final var rows = workbook.getSheet("Resultados");
      assertThat(rows.getLastRowNum()).isEqualTo(1);
      assertThat(rows.getRow(1).getCell(5).getStringCellValue()).isEqualTo("Aprobado");
    }
    final var empty =
        new InstrumentExportQuery(
            f.yearId(), f.pathId(), null, "sin coincidencias", null, null, null, View.SUMMARY);
    assertThat(requireNonNull(export.pdfData(f.institutionId(), empty).getBody()).rows()).isEmpty();
    try (final var workbook =
        WorkbookFactory.create(
            new ByteArrayInputStream(
                requireNonNull(export.xlsx(f.institutionId(), empty).getBody())))) {
      assertThat(workbook.getSheet("Resultados").getLastRowNum()).isZero();
    }
    final var forbidden =
        new InstrumentExportQuery(
            f.yearId(), f.cavPathId(), f.violinId(), null, null, null, null, View.CLASSES);
    assertThatThrownBy(() -> export.xlsx(f.institutionId(), forbidden))
        .isInstanceOf(TrainingPathNotFoundException.class);

    grant(null, PermissionCode.REPORT_INSTRUMENTS_READ);
    final var noOffer =
        new InstrumentExportQuery(
            f.yearId(), f.pathId(), f.violinId(), null, null, null, null, View.CLASSES);
    final var noOfferPdf = requireNonNull(export.pdfData(f.institutionId(), noOffer).getBody());
    assertThat(noOfferPdf.report().filters()).containsEntry("Instrumento", "Violín");
    assertThat(noOfferPdf.rows()).isEmpty();
    try (final var workbook =
        WorkbookFactory.create(
            new ByteArrayInputStream(
                requireNonNull(export.xlsx(f.institutionId(), noOffer).getBody())))) {
      assertThat(workbook.getSheet("Resultados").getLastRowNum()).isZero();
    }
  }

  @Test
  void reportsGroupCapacityOnceForSharedTeachersAndScopesTheRosterToTheClass() {
    final UUID[] classes =
        tx(
            () -> {
              final var guitar = offeredCourse(f.guitarId());
              final var violin = offeredCourse(f.violinId());
              final var institution = guitar.getInstitution();
              final var ana = persist(InstitutionalTestData.person(institution, "00020051"));
              final var bruno = persist(InstitutionalTestData.person(institution, "00020052"));
              final var group = groupClass(guitar, ana, "Guitarra grupal");
              persist(CourseClassTeacher.create(institution, group, bruno));
              final var foreign =
                  groupClass(violin, ana, "Guitarra CAV", requireNonNull(guitar.getInstrument()));
              final var monday =
                  persist(CourseClassDay.create(institution, group, CourseDay.MONDAY, 5, null));
              final var first = range(monday, 9, 10);
              final var second = range(monday, 10, 11);
              final var tuesday =
                  persist(CourseClassDay.create(institution, group, CourseDay.TUESDAY, null, null));
              range(tuesday, 9, 10);
              for (final var doc : List.of("00020053", "00020054", "00020055")) {
                final var enrollment = enroll(student(institution, doc), group);
                assign(enrollment, doc.equals("00020055") ? second : first, null);
              }
              return new UUID[] {group.getId(), foreign.getId()};
            });
    grant(f.pathId(), PermissionCode.REPORT_INSTRUMENTS_READ);
    final var page = PageRequest.of(0, 10);

    final var response =
        controller.instrumentClasses(f.institutionId(), f.guitarId(), f.yearId(), null, page);
    assertThat(response.totalItems()).isEqualTo(2);
    final var group =
        response.items().stream()
            .filter(item -> item.id().equals(classes[0]))
            .findFirst()
            .orElseThrow();
    assertThat(group.teachers()).hasSize(2);
    assertThat(group.studentCount()).isEqualTo(3);
    assertThat(group.days())
        .extracting(
            day -> day.dayOfWeek(),
            day -> day.capacity(),
            day -> day.occupied(),
            day -> day.remaining())
        .containsExactly(tuple(CourseDay.MONDAY, 5, 3, 2), tuple(CourseDay.TUESDAY, null, 0, null));
    assertThat(group.days().getFirst().schedules())
        .hasSize(2)
        .allSatisfy(schedule -> assertThat(schedule.slots()).isEmpty());
    final var roster =
        controller.instrument(
            f.institutionId(),
            f.guitarId(),
            f.yearId(),
            null,
            group.id(),
            null,
            null,
            PageRequest.of(0, 1));
    assertThat(requireNonNull(roster.selectedClass()).courseClassLabel()).isEqualTo("Clase 1");
    assertThat(roster.enrollments().items()).hasSize(1);
    assertThat(roster.enrollments().totalItems()).isEqualTo(3);
    assertThat(roster.instrument().totalStudents()).isEqualTo(5);
    assertThatThrownBy(
            () ->
                controller.instrument(
                    f.institutionId(),
                    f.guitarId(),
                    f.yearId(),
                    null,
                    classes[1],
                    null,
                    null,
                    page))
        .isInstanceOf(ScopedResourceNotFoundException.class);
  }

  @Test
  void freesAnIndividualSlotButRespectsTheDailyLimitAndTheClosedClass() {
    final UUID assignmentId =
        tx(
            () -> {
              final var course = offeredCourse(f.guitarId());
              final var enrollment =
                  em.createQuery(
                          """
          SELECT enrollment FROM CourseEnrollment enrollment
          WHERE enrollment.course.id = :course AND enrollment.status = ENROLLED
          """,
                          CourseEnrollment.class)
                      .setParameter("course", course.getId())
                      .getSingleResult();
              final var monday =
                  persist(
                      CourseClassDay.create(
                          course.getInstitution(),
                          enrollment.getCourseClass(),
                          CourseDay.MONDAY,
                          1,
                          30));
              final var range = range(monday, 9, 10);
              final var first =
                  persist(
                      CourseIndividualSlot.create(
                          course.getInstitution(), range, LocalTime.of(9, 0), LocalTime.of(9, 30)));
              persist(
                  CourseIndividualSlot.create(
                      course.getInstitution(), range, LocalTime.of(9, 30), LocalTime.of(10, 0)));
              return assign(enrollment, range, first).getId();
            });
    grant(f.pathId(), PermissionCode.REPORT_INSTRUMENTS_READ);

    final var full = guitarClass();
    assertThat(full.availability()).isEqualTo(InstrumentReportClassResponse.Availability.FULL);
    assertThat(full.days().getFirst().remaining()).isZero();
    assertThat(full.days().getFirst().schedules().getFirst().slots())
        .extracting(slot -> slot.occupied(), slot -> slot.available())
        .containsExactly(tuple(true, false), tuple(false, false));

    tx(
        () -> {
          em.find(CourseEnrollmentSchedule.class, assignmentId).release(Instant.now());
          return assignmentId;
        });
    final var released = guitarClass();
    assertThat(released.availability())
        .isEqualTo(InstrumentReportClassResponse.Availability.AVAILABLE);
    assertThat(released.studentCount()).isEqualTo(2);
    assertThat(released.days().getFirst().remaining()).isEqualTo(1);
    assertThat(released.days().getFirst().schedules().getFirst().slots())
        .extracting(slot -> slot.occupied(), slot -> slot.available())
        .containsExactly(tuple(false, true), tuple(false, true));

    tx(
        () -> {
          offeredCourse(f.guitarId()).updateStatus(CourseStatus.CLOSED);
          return assignmentId;
        });
    final var closed = guitarClass();
    assertThat(closed.availability()).isEqualTo(InstrumentReportClassResponse.Availability.CLOSED);
    assertThat(closed.days().getFirst().remaining()).isZero();
  }

  private InstrumentReportClassResponse guitarClass() {
    return controller
        .instrumentClasses(f.institutionId(), f.guitarId(), f.yearId(), null, PageRequest.of(0, 10))
        .items()
        .getFirst();
  }

  private Course offeredCourse(final UUID instrumentId) {
    return em.createQuery(
            "SELECT course FROM Course course WHERE course.instrument.id = :instrument",
            Course.class)
        .setParameter("instrument", instrumentId)
        .getSingleResult();
  }

  private CourseClass groupClass(final Course model, final Person teacher, final String name) {
    return groupClass(model, teacher, name, requireNonNull(model.getInstrument()));
  }

  private CourseClass groupClass(
      final Course model, final Person teacher, final String name, final Instrument instrument) {
    return groupClass(model, teacher, name, instrument, 20);
  }

  private CourseClass groupClass(
      final Course model,
      final Person teacher,
      final String name,
      final Instrument instrument,
      final int order) {
    final var subject =
        persist(
            AcademicSpace.create(
                model.getInstitution(),
                name,
                null,
                AcademicSpaceType.SUBJECT,
                AcademicSpaceFormat.GRUPAL,
                true));
    return courseClass(
        placement(model.getStudyPlan(), subject, order),
        model.getAcademicYear(),
        instrument,
        teacher);
  }

  private CourseClassSchedule range(final CourseClassDay day, final int start, final int end) {
    return persist(
        CourseClassSchedule.create(
            day.getInstitution(), day, LocalTime.of(start, 0), LocalTime.of(end, 0)));
  }

  private CourseEnrollmentSchedule assign(
      final CourseEnrollment enrollment,
      final CourseClassSchedule range,
      final @Nullable CourseIndividualSlot slot) {
    return persist(
        CourseEnrollmentSchedule.create(
            enrollment.getInstitution(),
            enrollment,
            range,
            slot,
            range.getDay().getDayOfWeek(),
            slot == null ? range.getStartTime() : slot.getStartTime(),
            slot == null ? range.getEndTime() : slot.getEndTime()));
  }

  private PaginatedResponse<AcademicSelectionOptionResponse> yearOptions(
      final @Nullable PermissionCode operation, final @Nullable UUID id, final Pageable page) {
    return options.institutional(
        f.institutionId(), "academic-years", null, null, null, null, null, operation, id, page);
  }

  private List<Tuple> instruments() {
    return enrollmentController.countStudentsByInstrument(f.institutionId(), f.yearId()).stream()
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
    return placement(plan, space, null, order);
  }

  private StudyPlanSpace placement(
      final StudyPlan plan,
      final AcademicSpace space,
      final @Nullable AcademicLevel level,
      final int order) {
    return persist(
        StudyPlanSpace.create(
            plan.getInstitution(),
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
      final Person teacher) {
    final var institution = placement.getInstitution();
    final var course = persist(Course.create(institution, placement, year, instrument));
    final var courseClass = persist(CourseClass.create(institution, course, 1));
    persist(CourseClassTeacher.create(institution, courseClass, teacher));
    return courseClass;
  }

  private void submitApplicationWithoutEnrollment(
      final StudyPlan plan, final AcademicYear year, final Course course) {
    final var institution = plan.getInstitution();
    year.transitionTo(AcademicYearStatus.ACTIVE);
    final var now = Instant.now();
    final var period =
        persist(
            EnrollmentPeriod.builder()
                .institution(institution)
                .academicYear(year)
                .name("Inscripción a Piano")
                .startDate(now.minusSeconds(3600))
                .endDate(now.plusSeconds(3600))
                .status(EnrollmentPeriodStatus.OPEN)
                .build());
    em.flush();
    period.markScopeConfigured();
    final var offering = EnrollmentPeriodOffering.create(period, plan);
    offering.selectLevels(List.of(), true);
    period.getOfferings().add(offering);
    persist(offering);
    em.flush();

    final var applicant = persist(InstitutionalTestData.person(institution, "00020044"));
    final var application =
        persist(
            EnrollmentApplication.createForTrainingPath(
                institution, applicant, plan.getTrainingPath(), year, period));
    final var selection =
        EnrollmentApplicationCourse.create(institution, application, course, null);
    application.getCourseSelections().add(selection);
    persist(selection);
    em.flush();
    application.submit();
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
    grant(
        onlyPath,
        PermissionCode.REPORT_OVERVIEW_READ,
        PermissionCode.REPORT_INSTRUMENTS_READ,
        PermissionCode.REPORT_TEACHERS_READ,
        PermissionCode.REPORT_SPACE_RESULTS_READ,
        PermissionCode.COURSE_ENROLLMENT_READ);
  }

  private UUID grant(final @Nullable UUID onlyPath, final PermissionCode... permissions) {
    final UUID role = UUID.randomUUID();
    final UUID assignment = UUID.randomUUID();
    tx(
        () -> {
          jdbcTemplate.update(
              "INSERT INTO roles (role_id, code, name, scope, is_system, institution_id, created_at, updated_at) VALUES (?, ?, ?, 'INSTITUTION', false, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
              role,
              "REPORT_" + role,
              "Reportes " + role,
              f.institutionId());
          for (final var permission : permissions) {
            jdbcTemplate.update(
                "INSERT INTO role_permissions (role_id, permission_id) SELECT ?, permission_id FROM permissions WHERE code = ?",
                role,
                permission.getCode());
          }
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
    return assignment;
  }

  private void revokeGrant(final UUID assignment) {
    final UUID role =
        requireNonNull(
            jdbcTemplate.queryForObject(
                "SELECT role_id FROM person_role_assignments WHERE person_role_assignment_id = ?",
                UUID.class,
                assignment));
    authenticatePlatformAdministrator();
    revokeRole.execute(f.institutionId(), f.readerId(), role, true);
    authenticate();
  }

  private void authenticate() {
    authenticateInstitutionalSession(f.institutionId(), f.readerId(), "00019001");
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
      UUID yearId,
      UUID pathId,
      UUID cavPathId,
      UUID professoradoOnlyYearId,
      UUID guitarId,
      UUID violinId) {}
}
