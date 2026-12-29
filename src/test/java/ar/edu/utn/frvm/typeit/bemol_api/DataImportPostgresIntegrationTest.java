package ar.edu.utn.frvm.typeit.bemol_api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassSchedule;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlan;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.StudyPlanSpace;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.TrainingPath;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceType;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicYearStatus;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.ApprovalMode;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.RequirementType;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditEventRecorder;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.SystemRoleCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AssignPersonSystemRoleUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.InstitutionRoleProvisioner;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.exceptions.DataImportException;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.services.DataImportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.audit.InstitutionalAuditAction;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData;
import jakarta.persistence.EntityManager;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@AutoConfigureMockMvc(addFilters = false)
class DataImportPostgresIntegrationTest extends DatabaseMigrationTestSupport {
  @Autowired DataImportUseCase imports;
  @Autowired AssignPersonSystemRoleUseCase roles;
  @Autowired InstitutionRoleProvisioner provisioner;
  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired MockMvc mvc;
  @Autowired StringRedisTemplate redis;
  @MockitoSpyBean AuditEventRecorder audit;

  private UUID institution;
  private UUID actor;

  @BeforeEach
  void authenticateAuthority() {
    tx(
        () -> {
          var tenant =
              InstitutionalTestData.createInstitution(em, "Importación " + UUID.randomUUID());
          provisioner.provision(tenant);
          var user = InstitutionalTestData.createUser(em, tenant, "99987000");
          roles.execute(user.getPerson(), SystemRoleCode.INSTITUTIONAL_AUTHORITY);
          institution = tenant.getId();
          actor = user.getPerson().getId();
          var principal =
              JwtAuthenticatedUser.builder()
                  .userId(user.getId())
                  .personId(actor)
                  .institutionId(institution)
                  .documentNumber("99987000")
                  .build();
          SecurityContextHolder.getContext()
              .setAuthentication(new TestingAuthenticationToken(principal, ""));
          return tenant.getId();
        });
  }

  @Test
  void previewsWithoutWritesAndCommitsOneAuditedReceiptWithoutAccess() throws Exception {
    var kind = ImportType.PEOPLE_STUDENTS;
    var file = peopleFile("00087001", "00087002");
    mvc.perform(
            multipart(
                    "/api/v1/institutions/{institutionId}/data-imports/people-students/validate",
                    institution)
                .file(
                    new MockMultipartFile("file", "padrón.xlsx", "application/octet-stream", file)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.counts.validRows").value(2))
        .andExpect(jsonPath("$.rows[0].number").value(2))
        .andExpect(jsonPath("$.rows[0].action").value("CREATE_PERSON_AND_STUDENT"))
        .andExpect(jsonPath("$.rows[0].values[0]").value("00087001"))
        .andExpect(jsonPath("$.rows[0].values[5]").value("Argentina [ARG]"));
    var preview = imports.validate(kind, institution, file);
    assertThat(preview.confirmable()).isTrue();
    assertThat(count("people")).isEqualTo(1);
    assertThat(count("students")).isZero();

    assertThatThrownBy(
            () ->
                imports.confirm(kind, institution, preview.validationId(), peopleFile("00087003")))
        .isInstanceOf(DataImportException.class);
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    var gate = new java.util.concurrent.CyclicBarrier(2);
    ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportResult result;
    try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
      java.util.concurrent.Callable<
              ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportResult>
          confirm =
              () -> {
                SecurityContextHolder.getContext().setAuthentication(authentication);
                try {
                  gate.await(10, java.util.concurrent.TimeUnit.SECONDS);
                  return imports.confirm(kind, institution, preview.validationId(), file);
                } finally {
                  SecurityContextHolder.clearContext();
                }
              };
      var first = pool.submit(confirm);
      var second = pool.submit(confirm);
      result = first.get(20, java.util.concurrent.TimeUnit.SECONDS);
      assertThat(second.get(20, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(result);
    }
    redis.delete("data-import:validation:" + preview.validationId());
    assertThat(result.actorId()).isEqualTo(actor);
    assertThat(result.entityCounts())
        .containsEntry("studentsCreated", 2)
        .containsEntry("peopleCreated", 2);
    assertThat(imports.confirm(kind, institution, preview.validationId(), file)).isEqualTo(result);
    assertThat(count("people")).isEqualTo(3);
    assertThat(count("students")).isEqualTo(2);
    assertThat(count("users")).isEqualTo(1);
    assertThat(count("data_import_receipts")).isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_events WHERE institution_id = ? AND action = 'DATA_IMPORT_COMPLETED'",
                Long.class,
                institution))
        .isEqualTo(1L);

    var reuse = imports.validate(kind, institution, file);
    assertThat(reuse.counts().reusableRows()).isEqualTo(2);
    assertThat(reuse.rows()).extracting(row -> row.action().name()).containsOnly("REUSE_STUDENT");
    assertThat(reuse.entityCounts())
        .containsEntry("peopleReused", 2)
        .containsEntry("studentsReused", 2);
  }

  @Test
  void rollsBackPeopleStudentsRolesAndReceiptWhenFinalAuditFails() throws Exception {
    var kind = ImportType.PEOPLE_STUDENTS;
    var file = peopleFile("00087101", "00087102");
    var preview = imports.validate(kind, institution, file);
    doThrow(new IllegalStateException("Prueba de rollback"))
        .when(AopTestUtils.<AuditEventRecorder>getUltimateTargetObject(audit))
        .recordCurrentActor(
            any(),
            eq(null),
            eq(InstitutionalAuditAction.DATA_IMPORT_COMPLETED),
            any(),
            any(),
            any(),
            any());

    assertThatThrownBy(() -> imports.confirm(kind, institution, preview.validationId(), file))
        .isInstanceOf(IllegalStateException.class);
    assertThat(count("people")).isEqualTo(1);
    assertThat(count("students")).isZero();
    assertThat(count("data_import_receipts")).isZero();
    assertThat(count("person_role_assignments")).isEqualTo(1);
  }

  @Test
  void rejectsOtherInstitutionAndDuplicateDocuments() throws Exception {
    var kind = ImportType.PEOPLE_STUDENTS;
    assertThatThrownBy(() -> imports.template(kind, UUID.randomUUID(), null, null))
        .isInstanceOf(AccessDeniedException.class);
    var preview = imports.validate(kind, institution, peopleFile("00087201", "00087201"));
    assertThat(preview.validationId()).isNull();
    assertThat(preview.counts().errorRows()).isEqualTo(2);
    assertThat(preview.issues())
        .allSatisfy(issue -> assertThat(issue.code()).isEqualTo("DUPLICATE_DNI"));
  }

  @Test
  void catchesSharedCapacityAndReusesExactMultiDayEnrollment() throws Exception {
    var kind = ImportType.COURSE_ENROLLMENTS;
    createCourseAndStudents();
    var bytes = imports.template(kind, institution, null, 2026);
    var tooMany = coursesFile(bytes, "00087301", "00087302");
    var preview = imports.validate(kind, institution, tooMany);
    assertThat(preview.confirmable()).isFalse();
    assertThat(preview.issues()).extracting("code").containsExactly("CAPACITY_EXCEEDED");
    assertThat(preview.rows()).isEmpty();
    assertThat(count("course_enrollments")).isZero();

    var valid =
        fill(
            coursesFile(bytes, "00087301"),
            book -> {
              var row = book.getSheet("Cursadas").getRow(1);
              row.createCell(11).setCellValue("Parcial");
              row.createCell(12).setCellValue(8);
            });
    var single = imports.validate(kind, institution, valid);
    assertThat(single.confirmable()).isTrue();
    assertThat(single.rows())
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.action().name()).isEqualTo("CREATE_ENROLLMENT");
              assertThat(row.values().get(0)).contains("Legajo 00087301").doesNotContain("[");
              assertThat(row.values().get(2)).startsWith("Clase ").doesNotContain("[");
              assertThat(row.values().get(3)).startsWith("Lunes ").doesNotContain("[");
            });
    assertThat(imports.confirm(kind, institution, single.validationId(), valid).entityCounts())
        .containsEntry("enrollmentsCreated", 1)
        .containsEntry("assignmentsCreated", 2)
        .containsEntry("gradesCreated", 1);
    assertThat(count("course_enrollment_grades")).isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForList(
                "SELECT evaluation FROM course_enrollment_grades WHERE institution_id = ? AND published_value IS NULL",
                String.class,
                institution))
        .containsExactly("Parcial");
    assertThat(count("course_enrollment_schedules")).isEqualTo(2);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT operation FROM course_enrollment_histories WHERE institution_id = ?",
                String.class,
                institution))
        .isEqualTo("IMPORTED_ENROLLMENT");
    assertThat(imports.validate(kind, institution, valid).counts().reusableRows()).isEqualTo(1);
  }

  @Test
  void importsPublishedGradesForHistoricalEnrollmentInClosedCourse() throws Exception {
    var kind = ImportType.COURSE_ENROLLMENTS;
    var courseId = createCourseAndStudents();
    tx(
        () -> {
          em.find(Course.class, courseId).close();
          return courseId;
        });
    assertThat(imports.years(institution)).containsExactly(2026);
    var template = imports.template(kind, institution, null, 2026);
    var assigned = coursesFile(template, "00087301");
    var file =
        fill(
            assigned,
            book -> {
              var row = book.getSheet("Cursadas").getRow(1);
              row.createCell(10).setCellValue("Aprobada");
              row.createCell(11).setCellValue("Parcial");
              row.createCell(12).setCellValue(8.5);
              row.createCell(14).setCellValue("9,25");
            });

    var preview = imports.validate(kind, institution, file);
    assertThat(preview.issues()).isEmpty();
    assertThat(preview.entityCounts()).containsEntry("gradesCreated", 2);
    assertThat(imports.confirm(kind, institution, preview.validationId(), file).entityCounts())
        .containsEntry("gradesCreated", 2);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT academic_status FROM course_enrollments WHERE institution_id = ?",
                String.class,
                institution))
        .isEqualTo("PASSED");
    assertThat(
            jdbcTemplate.queryForList(
                "SELECT published_evaluation FROM course_enrollment_grades WHERE institution_id = ?",
                String.class,
                institution))
        .containsExactlyInAnyOrder("Parcial", "Evaluación 2");
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM course_enrollment_schedules WHERE institution_id = ? AND released_at IS NULL",
                Long.class,
                institution))
        .isZero();
    assertThat(imports.validate(kind, institution, file).counts().reusableRows()).isEqualTo(1);
  }

  private long count(String table) {
    return jdbcTemplate.queryForObject(
        "SELECT count(*) FROM " + table + " WHERE institution_id = ?", Long.class, institution);
  }

  private byte[] peopleFile(String... documents) throws Exception {
    var template = imports.template(ImportType.PEOPLE_STUDENTS, institution, null, null);
    return fill(
        template,
        book -> {
          var sheet = book.getSheet("Personas");
          for (int index = 0; index < documents.length; index++) {
            var row = sheet.createRow(index + 1);
            row.createCell(0).setCellValue(documents[index]);
            row.createCell(1).setCellValue("Juliana");
            row.createCell(2).setCellValue("Pérez");
            row.createCell(3).setCellValue("2000-01-01");
            row.createCell(4).setCellValue("03534100000");
            row.createCell(5).setCellValue("Argentina [ARG]");
          }
        });
  }

  private byte[] coursesFile(byte[] template, String... documents) throws Exception {
    return fill(
        template,
        book -> {
          var sheet = book.getSheet("Cursadas");
          String courseLabel =
              catalogLabel(book, value -> value.contains("Guitarra") && !value.contains("\n"));
          String classLabel = catalogLabel(book, value -> value.startsWith("Clase"));
          String monday = catalogLabel(book, value -> value.startsWith("Lunes"));
          String tuesday = catalogLabel(book, value -> value.startsWith("Martes"));
          for (int index = 0; index < documents.length; index++) {
            var row = sheet.createRow(index + 1);
            String document = documents[index];
            row.createCell(0)
                .setCellValue(catalogLabel(book, value -> value.endsWith("Legajo " + document)));
            row.createCell(1).setCellValue(courseLabel);
            row.createCell(2).setCellValue(classLabel);
            row.createCell(3).setCellValue(monday);
            row.createCell(4).setCellValue(tuesday);
          }
        });
  }

  private String catalogLabel(XSSFWorkbook book, java.util.function.Predicate<String> matches) {
    for (var row : book.getSheet("Catalogos")) {
      var value = row.getCell(0).getStringCellValue();
      if (matches.test(value)) {
        return value;
      }
    }
    throw new AssertionError("Opción ausente de la plantilla");
  }

  private byte[] fill(byte[] template, Consumer<XSSFWorkbook> update) throws Exception {
    try (var book = new XSSFWorkbook(new ByteArrayInputStream(template));
        var bytes = new ByteArrayOutputStream()) {
      update.accept(book);
      book.write(bytes);
      return bytes.toByteArray();
    }
  }

  private UUID createCourseAndStudents() {
    return tx(
        () -> {
          var tenant = em.find(Institution.class, institution);
          for (var document : List.of("00087301", "00087302")) {
            var person = persist(InstitutionalTestData.person(tenant, document));
            persist(
                Student.builder()
                    .institution(tenant)
                    .person(person)
                    .fileNumber(document)
                    .enrollmentDate(LocalDate.of(2026, 1, 1))
                    .build());
          }
          var path = persist(TrainingPath.create(tenant, "Trayecto", null));
          var plan =
              persist(StudyPlan.create(tenant, path, "Plan", LocalDate.of(2026, 1, 1), null));
          plan.activate();
          var space =
              persist(
                  AcademicSpace.create(
                      tenant,
                      "Guitarra",
                      null,
                      AcademicSpaceType.SUBJECT,
                      AcademicSpaceFormat.GRUPAL,
                      false));
          var placement =
              persist(
                  StudyPlanSpace.create(
                      tenant,
                      plan,
                      space,
                      null,
                      RequirementType.REQUIRED,
                      1,
                      ApprovalMode.PROMOTION));
          var year =
              persist(
                  AcademicYear.create(
                      tenant,
                      2026,
                      LocalDate.of(2026, 1, 1),
                      LocalDate.of(2026, 12, 31),
                      LocalDate.of(2026, 1, 1)));
          year.transitionTo(AcademicYearStatus.ACTIVE);
          var course = persist(Course.create(tenant, placement, year, null));
          var group = persist(CourseClass.create(tenant, course, 1));
          for (var weekday : List.of(CourseDay.MONDAY, CourseDay.TUESDAY)) {
            var day = persist(CourseClassDay.create(tenant, group, weekday, 1, null));
            persist(
                CourseClassSchedule.create(tenant, day, LocalTime.of(10, 0), LocalTime.of(11, 0)));
          }
          return course.getId();
        });
  }

  private <T> T tx(Supplier<T> work) {
    return new TransactionTemplate(transactions).execute(status -> work.get());
  }

  private <T> T persist(T entity) {
    return InstitutionalTestData.persist(em, entity);
  }
}
