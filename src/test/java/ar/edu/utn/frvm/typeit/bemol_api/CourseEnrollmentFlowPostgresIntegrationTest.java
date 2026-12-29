package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.*;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.*;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.InstrumentIcon;
import ar.edu.utn.frvm.typeit.bemol_api.academic.exceptions.AcademicValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.AcademicYearStatusRequest;
import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.CourseClassDayRequest;
import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.CourseClassRequest;
import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.CourseClassScheduleRequest;
import ar.edu.utn.frvm.typeit.bemol_api.academic.payloads.ReplaceCourseClassesRequest;
import ar.edu.utn.frvm.typeit.bemol_api.academic.services.ReplaceCourseClassesUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.academic.services.UpdateAcademicYearStatusUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.SystemRoleCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.ScopedResourceNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AssignPersonSystemRoleUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.InstitutionRoleProvisioner;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.*;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.*;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentApplicationNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentPeriodClosedException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.*;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.*;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.*;
import ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData;
import jakarta.persistence.EntityManager;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import org.hibernate.SessionFactory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class CourseEnrollmentFlowPostgresIntegrationTest extends DatabaseMigrationTestSupport {
  @Autowired EntityManager em;
  @Autowired MockMvc http;
  @Autowired ReplaceCourseClassesUseCase replaceClasses;
  @Autowired PlatformTransactionManager transactions;
  @Autowired CourseEnrollmentService enrollments;
  @Autowired CreateCourseEnrollmentUseCase creation;
  @Autowired PrerequisiteOverrideUseCase overrides;
  @Autowired EnrollmentApplicationService applications;
  @Autowired ApproveEnrollmentApplicationUseCase approve;
  @Autowired RejectEnrollmentApplicationCourseUseCase reject;
  @Autowired ListCourseEnrollmentOptionsUseCase options;
  @Autowired ListEnrollmentApplicationCoursesUseCase catalog;
  @Autowired ListCourseWaitlistUseCase waitlist;
  @Autowired CourseIndividualSlotFactory slots;
  @Autowired InstitutionRoleProvisioner roles;
  @Autowired AssignPersonSystemRoleUseCase assignRole;
  @Autowired TeacherCourseService teaching;
  @Autowired UpdateAcademicYearStatusUseCase closeYear;
  @Autowired CreateEnrollmentPeriodUseCase createPeriod;
  @Autowired UpdateEnrollmentPeriodUseCase updatePeriod;
  @Autowired UpdateEnrollmentPeriodStatusUseCase periodStatus;
  @Autowired DeleteEnrollmentPeriodUseCase deletePeriod;
  @Autowired RequestEnrollmentDocumentsUseCase requestDocuments;
  @Autowired EnrollmentAttachmentService attachments;

  @Autowired
  ar.edu.utn.frvm.typeit.bemol_api.institutional.services.GuardianLinkAttachmentService
      guardianAttachments;

  @BeforeEach
  void authenticateManagementOperations() {
    authenticatePlatformAdministrator();
  }

  @Test
  void auditsPeriodAdmissionDocumentsAndEnrollmentAsOneTransactionalWorkflow() throws Exception {
    org.mockito.Mockito.doReturn(true)
        .when(storageService)
        .deletePhysicalFile(org.mockito.ArgumentMatchers.anyString());
    org.mockito.Mockito.doReturn(
            new ar.edu.utn.frvm.typeit.bemol_api.common.storage.StorageService.PresignedUpload(
                "https://r2.example/put",
                Instant.parse("2026-09-24T12:10:00Z"),
                Map.of("Content-Type", "application/pdf")))
        .when(storageService)
        .presignUpload(
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyLong(),
            org.mockito.ArgumentMatchers.any());
    org.mockito.Mockito.doReturn(
            new ar.edu.utn.frvm.typeit.bemol_api.common.storage.StorageService.ObjectMetadata(
                "application/pdf", 128L))
        .when(storageService)
        .headObject(org.mockito.ArgumentMatchers.anyString());
    final var f = fixture(false);
    final UUID planId =
        tx(() -> em.find(Course.class, f.courseId()).getStudyPlanSpace().getStudyPlan().getId());
    final var offerings = List.of(new EnrollmentPeriodOfferingRequest(planId, List.of(), true));
    final var from = Instant.now().plusSeconds(86400);
    final UUID periodId =
        createPeriod
            .execute(
                f.institutionId(),
                new CreateEnrollmentPeriodRequest(
                    f.yearId(), "Período auditado", from, from.plusSeconds(3600), offerings))
            .id();
    final var change =
        new UpdateEnrollmentPeriodRequest(
            "Período actualizado", from, from.plusSeconds(7200), offerings);
    updatePeriod.execute(f.institutionId(), periodId, change);
    updatePeriod.execute(f.institutionId(), periodId, change);
    periodStatus.execute(
        f.institutionId(),
        periodId,
        new EnrollmentPeriodStatusRequest(EnrollmentPeriodStatus.CLOSED));
    periodStatus.execute(
        f.institutionId(),
        periodId,
        new EnrollmentPeriodStatusRequest(EnrollmentPeriodStatus.CLOSED));
    deletePeriod.execute(f.institutionId(), periodId);
    assertThat(auditActions(periodId))
        .containsExactlyInAnyOrder(
            "ENROLLMENT_PERIOD_CREATED",
            "ENROLLMENT_PERIOD_UPDATED",
            "ENROLLMENT_PERIOD_STATUS_CHANGED",
            "ENROLLMENT_PERIOD_DELETED");

    final var request = submitted(f, "00014001");
    final var draft = draft(f, "00014002");
    applications.updateDraft(
        draft.personId(),
        draft.applicationId(),
        new UpdateEnrollmentDraftRequest(null, revision(draft)));
    select(draft, f.courseId());
    select(draft, f.courseId());
    assertThat(auditActions(draft.applicationId()))
        .containsExactly("ENROLLMENT_APPLICATION_DRAFT_UPDATED");
    final UUID document =
        tx(
            () -> {
              final var value =
                  DocumentDefinition.create(em.find(Institution.class, f.institutionId()));
              value.update(
                  "Constancia", "Instrucciones privadas", List.of("application/pdf"), true);
              return persist(value).getId();
            });
    requestDocuments.execute(
        f.institutionId(),
        request.applicationId(),
        new CreateEnrollmentDocumentRequest(
            "Motivo privado del pedido",
            List.of(
                new EnrollmentDocumentRequestItem(
                    document, DocumentRequirementLevel.BEFORE_CONFIRMATION))));
    final UUID requirement =
        tx(
            () ->
                em.find(EnrollmentApplication.class, request.applicationId())
                    .getDocumentRequirements()
                    .getFirst()
                    .getId());
    final var admin = requireNonNull(SecurityContextHolder.getContext().getAuthentication());
    final var first = uploadEnrollmentAttachment(request.applicationId(), requirement, admin);
    final var second = uploadEnrollmentAttachment(request.applicationId(), requirement, admin);
    assertThat(auditActions(first.id())).containsExactly("ENROLLMENT_ATTACHMENT_UPLOADED");
    assertThat(auditActions(second.id())).containsExactly("ENROLLMENT_ATTACHMENT_REPLACED");
    attachments.review(
        request.applicationId(),
        second.id(),
        new DocumentReviewRequest(DocumentReviewStatus.OBSERVED, "Observación privada"),
        admin);
    attachments.deleteAttachment(request.applicationId(), second.id(), admin);
    final var replacement = uploadEnrollmentAttachment(request.applicationId(), requirement, admin);
    approve.executeProvisionally(f.institutionId(), request.applicationId(), null);
    attachments.review(
        request.applicationId(),
        replacement.id(),
        new DocumentReviewRequest(DocumentReviewStatus.ACCEPTED, ""),
        admin);
    approve.execute(f.institutionId(), request.applicationId(), null);
    final UUID linkId =
        tx(
            () ->
                persist(
                        PersonGuardian.request(
                            em.find(Institution.class, f.institutionId()),
                            em.find(Person.class, request.personId()),
                            em.find(Person.class, draft.personId()),
                            GuardianRelationship.MOTHER,
                            true))
                    .getId());
    final var tutor =
        new JwtAuthenticatedUser(
            UUID.randomUUID(),
            request.personId(),
            "00014001",
            f.institutionId(),
            UUID.randomUUID(),
            "test");
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken(tutor, "", "ROLE_INSTITUTIONAL_USER"));
    final var presignedSupport =
        guardianAttachments.presignUpload(
            f.institutionId(),
            request.personId(),
            linkId,
            new ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.guardian
                .PresignGuardianAttachmentUploadRequest(
                "archivo-privado.pdf", "application/pdf", 128L));
    final var support =
        guardianAttachments.confirmUpload(
            f.institutionId(),
            request.personId(),
            linkId,
            new ar.edu.utn.frvm.typeit.bemol_api.institutional.payloads.guardian
                .ConfirmGuardianAttachmentUploadRequest(
                presignedSupport.storageKey(), "archivo-privado.pdf", "application/pdf", 128L));
    guardianAttachments.delete(f.institutionId(), request.personId(), linkId, support.id());
    org.mockito.Mockito.verify(storageService).deletePhysicalFile(presignedSupport.storageKey());
    assertThat(auditActions(support.id()))
        .containsExactlyInAnyOrder("GUARDIAN_ATTACHMENT_UPLOADED", "GUARDIAN_ATTACHMENT_DELETED");
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_events WHERE entity_id = ? AND acted_on_behalf AND actor_person_id = ? AND subject_person_id = ?",
                Long.class,
                support.id(),
                request.personId(),
                draft.personId()))
        .isEqualTo(2);
    authenticatePlatformAdministrator();
    final var enrollment = enroll(f, request);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM person_role_assignments a JOIN roles r ON r.role_id = a.role_id WHERE a.person_id = ? AND r.code = 'STUDENT'",
                Long.class,
                request.personId()))
        .isEqualTo(1);
    // Becoming a student is a legitimate promotion: the applicant keeps their session.
    org.mockito.Mockito.verify(sessionRevocation, org.mockito.Mockito.never())
        .revokeInstitutionalSessionsForPerson(
            org.mockito.ArgumentMatchers.eq(request.personId()),
            org.mockito.ArgumentMatchers.any());
    closeYear.execute(
        f.institutionId(), f.yearId(), new AcademicYearStatusRequest(AcademicYearStatus.CLOSED));
    assertThat(auditActions(enrollment.id()))
        .containsExactlyInAnyOrder("COURSE_ENROLLMENT_CREATED", "COURSE_ENROLLMENT_STATUS_CHANGED");
    final var closed = enrollments.get(f.institutionId(), enrollment.id());
    final var graded =
        enrollments.updateAcademicStatus(
            f.institutionId(),
            enrollment.id(),
            new UpdateAcademicEnrollmentStatusRequest(
                AcademicEnrollmentStatus.PASSED, "Motivo académico privado", closed.version()),
            null);
    final var corrected =
        enrollments.updateAcademicStatus(
            f.institutionId(),
            enrollment.id(),
            new UpdateAcademicEnrollmentStatusRequest(
                AcademicEnrollmentStatus.PASSED, "Motivo académico corregido", graded.version()),
            null);
    enrollments.updateAcademicStatus(
        f.institutionId(),
        enrollment.id(),
        new UpdateAcademicEnrollmentStatusRequest(
            AcademicEnrollmentStatus.PASSED, "Motivo académico corregido", corrected.version()),
        null);
    assertThat(auditActions(enrollment.id())).hasSize(4);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT details #>> '{after,academicStatus,code}' FROM audit_events WHERE entity_id = ? AND action = 'COURSE_ENROLLMENT_ACADEMIC_STATUS_CHANGED' AND details #>> '{after,academicStatus,code}' IS NOT NULL",
                String.class,
                enrollment.id()))
        .isEqualTo("PASSED");
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT details #>> '{fieldLabels,actionReason}' FROM audit_events WHERE entity_id = ? AND details #>> '{fieldLabels,actionReason}' IS NOT NULL",
                String.class,
                enrollment.id()))
        .isEqualTo("Motivo de la operación");
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT details #>> '{after,reviewStatus,label}' FROM audit_events WHERE entity_id = ? AND action = 'ENROLLMENT_ATTACHMENT_REVIEWED'",
                String.class,
                replacement.id()))
        .isEqualTo("Aceptado");
    assertThat(auditActions(request.applicationId()))
        .contains(
            "ENROLLMENT_DOCUMENTS_REQUESTED",
            "ENROLLMENT_APPLICATION_APPROVED_PROVISIONALLY",
            "ENROLLMENT_APPLICATION_APPROVED");
    assertThat(auditActions(draft.applicationId())).hasSize(2);
    final String details =
        jdbcTemplate.queryForObject(
            "SELECT string_agg(details::text, '') FROM audit_events WHERE institution_id = ?",
            String.class,
            f.institutionId());
    assertThat(details)
        .doesNotContain(
            "Instrucciones privadas",
            "archivo-privado.pdf",
            "Motivo privado",
            "Observación privada",
            "Motivo académico",
            "Colegio");
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_events WHERE entity_id = ? AND subject_person_id = ? AND actor_kind = 'PLATFORM'",
                Long.class,
                replacement.id(),
                request.personId()))
        .isEqualTo(2);
  }

  @Test
  void authorizesOneSelectionAndRevalidatesItUntilEnrollment() throws Exception {
    final var f = fixture(false);
    final var first = prerequisite(f, 2);
    final var draft = draft(f, "00015001");
    assertThatThrownBy(() -> select(draft, f.courseId()))
        .hasMessage(EnrollmentMessages.ACADEMIC_REQUIREMENTS_PENDING);

    final var actor = overrideActor(f, f.pathId(), draft(f, "00015002").personId());
    performWithCurrentAuth(
            MockMvcRequestBuilders.get(
                    "/api/v1/institutions/{id}/enrollment-applications/{applicationId}/prerequisite-override-courses",
                    f.institutionId(),
                    draft.applicationId())
                .param("search", "curso")
                .param("size", "1"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andExpect(
            MockMvcResultMatchers.jsonPath("$.items[0].courseId").value(f.courseId().toString()))
        .andExpect(MockMvcResultMatchers.jsonPath("$.items[0].eligibility.eligible").value(false));
    final var decision =
        new PrerequisiteOverrideRequest(UUID.randomUUID(), Set.of(first), "Autorización fundada");
    final var endpoint =
        "/api/v1/institutions/{id}/enrollment-applications/{applicationId}/courses/{courseId}/prerequisite-overrides";
    performWithCurrentAuth(
            MockMvcRequestBuilders.post(
                    endpoint, f.institutionId(), draft.applicationId(), f.courseId())
                .contentType("application/json")
                .content(
                    """
                {"requestId":"%s","prerequisiteIds":["%s"],"reason":"  "}
                """
                        .formatted(decision.requestId(), first)))
        .andExpect(MockMvcResultMatchers.status().isBadRequest());
    performWithCurrentAuth(
            MockMvcRequestBuilders.post(
                    endpoint, f.institutionId(), draft.applicationId(), f.courseId())
                .contentType("application/json")
                .content(
                    """
                {"requestId":"%s","prerequisiteIds":["%s"],"reason":"Autorización fundada"}
                """
                        .formatted(decision.requestId(), first)))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andExpect(MockMvcResultMatchers.jsonPath("$.authorityPersonId").value(actor.toString()))
        .andExpect(MockMvcResultMatchers.jsonPath("$.authorityName").isNotEmpty());
    final var recorded =
        overrides.authorizeSelection(
            f.institutionId(), draft.applicationId(), f.courseId(), decision);
    assertThat(recorded.selectionId()).isEqualTo(childId(draft));
    assertThat(
            overrides
                .applicationContext(f.institutionId(), draft.applicationId(), f.courseId())
                .decisions())
        .containsExactly(recorded);
    assertThat(auditActions(draft.applicationId())).containsExactly("COURSE_PREREQUISITE_OVERRIDE");

    authenticatePlatformAdministrator();
    completeDraft(draft);
    final var second = prerequisite(f, 3);
    assertThatThrownBy(
            () ->
                applications.submitApplication(
                    draft.personId(), draft.applicationId(), revision(draft)))
        .hasMessage(EnrollmentMessages.ACADEMIC_REQUIREMENTS_PENDING);
    authenticateActor(f, actor);
    overrides.authorizeSelection(
        f.institutionId(),
        draft.applicationId(),
        f.courseId(),
        new PrerequisiteOverrideRequest(UUID.randomUUID(), Set.of(second), "Segunda decisión"));
    authenticatePlatformAdministrator();
    applications.submitApplication(draft.personId(), draft.applicationId(), revision(draft));
    approve.execute(f.institutionId(), draft.applicationId(), null);

    final var third = prerequisite(f, 4);
    assertThatThrownBy(() -> enroll(f, draft))
        .hasMessage(EnrollmentMessages.ACADEMIC_REQUIREMENTS_PENDING);
    authenticateActor(f, actor);
    overrides.authorizeSelection(
        f.institutionId(),
        draft.applicationId(),
        f.courseId(),
        new PrerequisiteOverrideRequest(
            UUID.randomUUID(), Set.of(third), "Decisión para la confirmación"));
    authenticatePlatformAdministrator();
    final var enrollment = enroll(f, draft);
    assertThat(enroll(f, draft).id()).isEqualTo(enrollment.id());
    assertThat(overrides.enrollmentDecisions(f.institutionId(), enrollment.id())).hasSize(3);

    final var unrelated = draft(f, "00015003");
    assertThatThrownBy(() -> select(unrelated, f.courseId()))
        .hasMessage(EnrollmentMessages.ACADEMIC_REQUIREMENTS_PENDING);
  }

  @Test
  void keepsManualEnrollmentAndDecisionAtomicAndEnforcesDuplicatesAndCapacity() {
    final var f = fixture(false);
    final var prerequisite = prerequisite(f, 2);
    final var first = draft(f, "00015101");
    final var second = draft(f, "00015102");
    final var firstStudent = studentFor(f, first);
    final var secondStudent = studentFor(f, second);
    final var schedule = assignment(f).assignments();
    final var manual =
        new CreateManualCourseEnrollmentRequest(
            firstStudent, f.courseId(), f.classId(), schedule, null, null);
    final var authorizing =
        new PrerequisiteOverrideRequest(
            UUID.randomUUID(), Set.of(prerequisite), "Autorizar este ingreso");
    final var command = new ManualPrerequisiteOverrideRequest(manual, authorizing);
    assertThatThrownBy(() -> enrollments.createManual(f.institutionId(), manual, null))
        .hasMessage(EnrollmentMessages.ACADEMIC_REQUIREMENTS_PENDING);
    final var actor = overrideActor(f, f.pathId(), draft(f, "00015103").personId());
    final var enrolled = creation.manualWithOverride(f.institutionId(), command);
    assertThat(creation.manualWithOverride(f.institutionId(), command).id())
        .isEqualTo(enrolled.id());
    assertThat(overrides.enrollmentDecisions(f.institutionId(), enrolled.id()))
        .singleElement()
        .satisfies(
            record -> {
              assertThat(record.authorityPersonId()).isEqualTo(actor);
              assertThat(record.studentId()).isEqualTo(firstStudent);
              assertThat(record.requirements())
                  .extracting(requirement -> requirement.prerequisiteId())
                  .containsExactly(prerequisite);
            });
    assertThat(auditActions(enrolled.id()))
        .containsExactlyInAnyOrder("COURSE_ENROLLMENT_CREATED", "COURSE_PREREQUISITE_OVERRIDE");

    final var other =
        new PrerequisiteOverrideRequest(UUID.randomUUID(), Set.of(prerequisite), "Nuevo intento");
    assertThatThrownBy(
            () ->
                creation.manualWithOverride(
                    f.institutionId(), new ManualPrerequisiteOverrideRequest(manual, other)))
        .hasMessage(EnrollmentMessages.COURSE_ALREADY_ENROLLED);
    final var next =
        new CreateManualCourseEnrollmentRequest(
            secondStudent, f.courseId(), f.classId(), schedule, null, null);
    assertThatThrownBy(
            () ->
                creation.manualWithOverride(
                    f.institutionId(), new ManualPrerequisiteOverrideRequest(next, other)))
        .hasMessage(EnrollmentMessages.COURSE_CAPACITY_EXCEEDED);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT count(*) FROM course_prerequisite_decisions WHERE institution_id = ?",
                Long.class,
                f.institutionId()))
        .isEqualTo(1L);
  }

  @Test
  void rejectsCrossedScopesSelfAuthorizationAndClosedPeriodsAndDoesNotReuseRemovedSelections() {
    final var f = fixture(false);
    final var prerequisite = prerequisite(f, 2);
    final var draft = draft(f, "00015201");
    final var request =
        new PrerequisiteOverrideRequest(UUID.randomUUID(), Set.of(prerequisite), "Autorizar");
    final var foreignActor = draft(f, "00015202").personId();
    final var path =
        tx(
            () ->
                persist(
                        TrainingPath.create(
                            em.find(Institution.class, f.institutionId()), "Otro", null))
                    .getId());
    final var actor = draft(f, "00015203").personId();
    overrideActor(f, path, foreignActor);
    assertThatThrownBy(
            () ->
                catalog.forDraftOverride(
                    f.institutionId(), draft.applicationId(), null, PageRequest.of(0, 1)))
        .isInstanceOf(ScopedResourceNotFoundException.class);
    assertThatThrownBy(
            () ->
                overrides.authorizeSelection(
                    f.institutionId(), draft.applicationId(), f.courseId(), request))
        .isInstanceOf(ScopedResourceNotFoundException.class);

    overrideActor(f, f.pathId(), actor);
    final var approved =
        overrides.authorizeSelection(
            f.institutionId(), draft.applicationId(), f.courseId(), request);
    authenticatePlatformAdministrator();
    applications.updateDraft(
        draft.personId(),
        draft.applicationId(),
        new UpdateEnrollmentDraftRequest(
            EnrollmentDraftData.builder().courses(List.of()).build(), revision(draft)));
    assertThatThrownBy(() -> select(draft, f.courseId()))
        .hasMessage(EnrollmentMessages.ACADEMIC_REQUIREMENTS_PENDING);
    periodStatus.execute(
        f.institutionId(),
        f.periodId(),
        new EnrollmentPeriodStatusRequest(EnrollmentPeriodStatus.CLOSED));
    authenticateActor(f, actor);
    assertThat(
            overrides
                .authorizeSelection(f.institutionId(), draft.applicationId(), f.courseId(), request)
                .id())
        .isEqualTo(approved.id());
    assertThat(
            overrides
                .applicationContext(f.institutionId(), draft.applicationId(), f.courseId())
                .decisions())
        .isEmpty();
    assertThatThrownBy(
            () ->
                overrides.authorizeSelection(
                    f.institutionId(),
                    draft.applicationId(),
                    f.courseId(),
                    new PrerequisiteOverrideRequest(
                        UUID.randomUUID(), Set.of(prerequisite), "Nuevo")))
        .isInstanceOf(EnrollmentPeriodClosedException.class);

    overrideActor(f, f.pathId(), draft.personId());
    assertThatThrownBy(
            () ->
                catalog.forDraftOverride(
                    f.institutionId(), draft.applicationId(), null, PageRequest.of(0, 1)))
        .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    assertThatThrownBy(
            () ->
                overrides.authorizeSelection(
                    f.institutionId(), draft.applicationId(), f.courseId(), request))
        .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
  }

  @Test
  void requiresEveryPendingPrerequisiteBeforeAddingTheCourseToTheDraft() {
    final var f = fixture(false);
    final var first = prerequisite(f, 2);
    final var second = prerequisite(f, 3);
    final var draft = draft(f, "00015301");
    overrideActor(f, f.pathId(), draft(f, "00015302").personId());

    assertThatThrownBy(
            () ->
                overrides.authorizeSelection(
                    f.institutionId(),
                    draft.applicationId(),
                    f.courseId(),
                    new PrerequisiteOverrideRequest(UUID.randomUUID(), Set.of(first), "Parcial")))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessage(EnrollmentMessages.ACADEMIC_REQUIREMENTS_PENDING);
    assertThat(
            overrides
                .applicationContext(f.institutionId(), draft.applicationId(), f.courseId())
                .selectionId())
        .isNull();

    overrides.authorizeSelection(
        f.institutionId(),
        draft.applicationId(),
        f.courseId(),
        new PrerequisiteOverrideRequest(UUID.randomUUID(), Set.of(first, second), "Completa"));
    authenticatePlatformAdministrator();
    select(draft, f.courseId());
    assertThat(childId(draft)).isNotNull();
  }

  private UUID prerequisite(Fixture f, int order) {
    return tx(
        () -> {
          final var target = em.find(Course.class, f.courseId()).getStudyPlanSpace();
          final var institution = target.getInstitution();
          final var plan = target.getStudyPlan();
          final var space =
              persist(
                  AcademicSpace.create(
                      institution,
                      "Correlativa " + order,
                      null,
                      AcademicSpaceType.SUBJECT,
                      AcademicSpaceFormat.GRUPAL,
                      false));
          final var required =
              persist(
                  StudyPlanSpace.create(
                      institution,
                      plan,
                      space,
                      null,
                      RequirementType.REQUIRED,
                      order,
                      ApprovalMode.PROMOTION));
          return persist(
                  Prerequisite.create(
                      plan,
                      target,
                      required,
                      RequirementStage.TO_ENROLL,
                      RequiredCondition.REGULAR))
              .getId();
        });
  }

  private UUID studentFor(Fixture f, Request request) {
    return tx(
        () ->
            persist(
                    Student.builder()
                        .institution(em.find(Institution.class, f.institutionId()))
                        .person(em.find(Person.class, request.personId()))
                        .fileNumber(request.personId().toString())
                        .enrollmentDate(LocalDate.of(2026, 1, 1))
                        .build())
                .getId());
  }

  private UUID overrideActor(Fixture f, UUID path, UUID actor) {
    tx(
        () -> {
          grant(
              f,
              actor,
              null,
              List.of(
                  "COURSE_ENROLLMENT_READ",
                  "COURSE_ENROLLMENT_CREATE",
                  "ENROLLMENT_APPLICATION_READ"));
          grant(f, actor, path, List.of("COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE"));
          return null;
        });
    authenticateActor(f, actor);
    return actor;
  }

  private void grant(Fixture f, UUID actor, @Nullable UUID path, List<String> permissions) {
    final var role = UUID.randomUUID();
    final var assignment = UUID.randomUUID();
    jdbcTemplate.update(
        """
        INSERT INTO roles (role_id, code, name, scope, is_system, institution_id, created_at, updated_at)
        VALUES (?, ?, ?, 'INSTITUTION', false, ?, now(), now())
        """,
        role,
        "TEST_" + role,
        "Rol " + role,
        f.institutionId());
    for (final var permission : permissions) {
      jdbcTemplate.update(
          """
          INSERT INTO role_permissions (role_id, permission_id) SELECT ?, permission_id FROM permissions WHERE code = ?
          """,
          role,
          PermissionCode.valueOf(permission).getCode());
    }
    jdbcTemplate.update(
        """
        INSERT INTO person_role_assignments (person_role_assignment_id, person_id, role_id, institution_id, access_scope, created_at, updated_at)
        VALUES (?, ?, ?, ?, ?, now(), now())
        """,
        assignment,
        actor,
        role,
        f.institutionId(),
        path == null ? "INSTITUTION" : "TRAINING_PATHS");
    if (path != null) {
      jdbcTemplate.update(
          """
          INSERT INTO person_role_assignment_training_paths (person_role_assignment_id, training_path_id) VALUES (?, ?)
          """,
          assignment,
          path);
    }
  }

  private void authenticateActor(Fixture f, UUID actor) {
    authenticateInstitutionalSession(f.institutionId(), actor, "00015900");
  }

  private EnrollmentAttachmentResponse uploadEnrollmentAttachment(
      final UUID applicationId,
      final UUID requirementId,
      final org.springframework.security.core.Authentication auth) {
    final var presigned =
        attachments.presignUpload(
            applicationId,
            new PresignEnrollmentAttachmentUploadRequest(
                requirementId, "archivo-privado.pdf", "application/pdf", 128L),
            auth);
    return attachments.confirmUpload(
        applicationId,
        new ConfirmEnrollmentAttachmentUploadRequest(
            presigned.uploadId(), requirementId, "archivo-privado.pdf", "application/pdf", 128L),
        auth);
  }

  private List<String> auditActions(UUID id) {
    return jdbcTemplate
        .queryForList(
            "SELECT action FROM audit_events WHERE entity_id = ? ORDER BY occurred_at, audit_event_id",
            String.class,
            id)
        .stream()
        .map(value -> requireNonNull(value))
        .toList();
  }

  @Test
  void differentApplicantsCanRequestSameCourseAndCancellationReleasesRequest() {
    final var f = fixture(false);
    final var first = draft(f, "00001001");
    final var second = draft(f, "00001002");
    select(first, f.courseId());
    select(second, f.courseId());
    applications.cancelApplication(first.personId(), first.applicationId());
    assertThat(status(first)).isEqualTo("CANCELLED");
    assertThat(status(second)).isEqualTo("PENDING");
    final var next =
        tx(
            () -> {
              final var previous = em.find(EnrollmentApplication.class, first.applicationId());
              final var application =
                  persist(
                      EnrollmentApplication.createForTrainingPath(
                          previous.getInstitution(),
                          previous.getApplicantPerson(),
                          requireNonNull(previous.getTrainingPath()),
                          requireNonNull(previous.getAcademicYear()),
                          requireNonNull(previous.getEnrollmentPeriod())));
              return new Request(application.getId(), previous.getApplicantPerson().getId());
            });
    select(next, f.courseId());
    assertThat(status(next)).isEqualTo("PENDING");
  }

  @Test
  void parentApprovalCreatesNoEnrollmentAndCatalogIncludesCourseWithoutLevelOrInstrument() {
    final var f = fixture(false);
    final var request = submitted(f, "00002001");
    final var courseOptions =
        catalog.execute(
            f.institutionId(),
            request.personId(),
            request.applicationId(),
            null,
            null,
            null,
            PageRequest.of(0, 20));
    assertThat(courseOptions.getContent())
        .extracting(
            mappedEnrollmentCourseOptionResponse -> mappedEnrollmentCourseOptionResponse.courseId())
        .contains(f.courseId());
    assertThat(courseOptions.getContent().getFirst().hasCapacity()).isTrue();
    approve.execute(f.institutionId(), request.applicationId(), null);
    assertThat(
            enrollments
                .listOwn(f.institutionId(), request.personId(), null, null, PageRequest.of(0, 20))
                .items())
        .isEmpty();
    assertThat(status(request)).isEqualTo("PENDING");
  }

  @Test
  void catalogCapacityQueriesStayBoundedAcrossGroupAndIndividualCourses() {
    final var f = fixture(false);
    final var request = draft(f, "00012001");
    final var statistics =
        em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    final boolean statisticsEnabled = statistics.isStatisticsEnabled();
    statistics.setStatisticsEnabled(true);
    try {
      statistics.clear();
      assertThat(
              catalog
                  .execute(
                      f.institutionId(),
                      request.personId(),
                      request.applicationId(),
                      null,
                      null,
                      null,
                      PageRequest.of(0, 20))
                  .getContent())
          .hasSize(1)
          .allMatch(
              mappedEnrollmentCourseOptionResponse ->
                  mappedEnrollmentCourseOptionResponse.hasCapacity());
      final long singleCourseQueries = statistics.getPrepareStatementCount();

      final var individual = addCourse(f, true, "Individual", 2);
      addCourse(f, false, "Grupal adicional", 3);
      addCourse(f, true, "Otro individual", 4);
      statistics.clear();
      final var available =
          catalog.execute(
              f.institutionId(),
              request.personId(),
              request.applicationId(),
              null,
              null,
              null,
              PageRequest.of(0, 20));
      assertThat(available.getContent())
          .hasSize(4)
          .allMatch(
              mappedEnrollmentCourseOptionResponse ->
                  mappedEnrollmentCourseOptionResponse.hasCapacity());
      // A mixed page adds only the batch query for individual slots.
      assertThat(statistics.getPrepareStatementCount())
          .isLessThanOrEqualTo(singleCourseQueries + 1);

      enroll(f, approved(f, "00012002"));
      enroll(individual, approved(individual, "00012003"));
      final var remaining =
          catalog.execute(
              f.institutionId(),
              request.personId(),
              request.applicationId(),
              null,
              null,
              null,
              PageRequest.of(0, 20));
      assertThat(remaining.getContent())
          .filteredOn(value -> value.courseId().equals(f.courseId()))
          .allMatch(value -> !value.hasCapacity());
      assertThat(remaining.getContent())
          .filteredOn(value -> value.courseId().equals(individual.courseId()))
          .allMatch(
              mappedEnrollmentCourseOptionResponse ->
                  mappedEnrollmentCourseOptionResponse.hasCapacity());
    } finally {
      statistics.setStatisticsEnabled(statisticsEnabled);
    }
  }

  @Test
  void teacherClassPaginationIncludesMetadataForBothCourseFormats() {
    final var f = fixture(false);
    final var individual = addCourse(f, true, "Instrumental", 2);
    final var teacher =
        tx(
            () -> {
              final var institution = em.find(Institution.class, f.institutionId());
              final var person = persist(InstitutionalTestData.person(institution, "00013001"));
              assignRole.execute(person, SystemRoleCode.TEACHER, false);
              persist(
                  CourseClassTeacher.create(
                      institution, em.find(CourseClass.class, f.classId()), person));
              persist(
                  CourseClassTeacher.create(
                      institution, em.find(CourseClass.class, individual.classId()), person));
              return person.getId();
            });
    final var first = teaching.list(f.institutionId(), teacher, PageRequest.of(0, 1));
    final var second = teaching.list(f.institutionId(), teacher, PageRequest.of(1, 1));
    assertThat(first.totalItems()).isEqualTo(2);
    assertThat(second.totalItems()).isEqualTo(2);
    assertThat(first.items()).hasSize(1);
    assertThat(second.items()).hasSize(1);
    assertThat(List.of(first.items().getFirst(), second.items().getFirst()))
        .extracting(
            mappedTeacherCourseClassResponse ->
                mappedTeacherCourseClassResponse.academicSpaceName(),
            mappedTeacherCourseClassResponse -> mappedTeacherCourseClassResponse.instrumentName())
        .containsExactlyInAnyOrder(tuple("Curso", null), tuple("Instrumental", "Instrumental"));
  }

  @Test
  void lastGroupSeatIsAtomicAndWaitlistRequiresExplicitAcceptance() throws Exception {
    final var f = fixture(false);
    final var first = approved(f, "00003001");
    final var second = approved(f, "00003002");
    final var winners = race(f, first, second);
    assertThat(winners).hasSize(1);
    final var queued = status(first).equals("WAITLISTED") ? first : second;
    final var waiting = waitlist.execute(f.institutionId(), f.courseId());
    assertThat(waiting).hasSize(1);
    assertThat(waiting.getFirst().waitlistNumber()).isEqualTo(1);
    assertThat(waiting.getFirst().hasCapacity()).isFalse();
    assertThat(
            catalog
                .execute(
                    f.institutionId(),
                    queued.personId(),
                    queued.applicationId(),
                    null,
                    null,
                    null,
                    PageRequest.of(0, 20))
                .getContent()
                .getFirst()
                .hasCapacity())
        .isFalse();
    enrollments.withdraw(
        f.institutionId(),
        winners.getFirst().id(),
        new WithdrawCourseEnrollmentRequest(
            CourseWithdrawalType.VOLUNTARY, "Baja", winners.getFirst().version()),
        null);
    assertThat(status(queued)).isEqualTo("WAITLISTED");
    assertThat(waitlist.execute(f.institutionId(), f.courseId()).getFirst().hasCapacity()).isTrue();
    final var accepted = enroll(f, queued);
    assertThat(accepted.status()).isEqualTo(CourseEnrollmentStatus.ENROLLED);
    assertThat(accepted.academicStatus()).isEqualTo(AcademicEnrollmentStatus.IN_PROGRESS);
    assertThat(waitlist.execute(f.institutionId(), f.courseId())).isEmpty();
    assertThat(auditActions(winners.getFirst().id()))
        .contains("COURSE_ENROLLMENT_CREATED", "COURSE_ENROLLMENT_STATUS_CHANGED");
    assertThat(auditActions(queued.applicationId()))
        .contains("ENROLLMENT_APPLICATION_COURSE_WAITLISTED");
  }

  @Test
  void individualSlotCannotBeAssignedTwiceAndOptionsAreReadOnly() throws Exception {
    final var f = fixture(true);
    final var first = approved(f, "00004001");
    final var second = approved(f, "00004002");
    final Long before = slotCount(f);
    assertThat(options.execute(f.institutionId(), f.courseId()).classes()).hasSize(1);
    assertThat(options.execute(f.institutionId(), f.courseId()).classes()).hasSize(1);
    assertThat(slotCount(f)).isEqualTo(before);
    assertThat(race(f, first, second)).hasSize(1);
    final var periods =
        options
            .execute(f.institutionId(), f.courseId())
            .classes()
            .getFirst()
            .days()
            .getFirst()
            .schedules()
            .getFirst()
            .individualSlots();
    assertThat(periods).filteredOn(slot -> !slot.available()).hasSize(1);
    assertThat(periods)
        .filteredOn(
            mappedCourseIndividualSlotOptionResponse ->
                mappedCourseIndividualSlotOptionResponse.available())
        .hasSize(1);
  }

  @Test
  void rejectedChildWrongParentAndWrongScheduleAreRejected() {
    final var f = fixture(false);
    final var first = approved(f, "00005001");
    final UUID childId = childId(first);
    final var request = assignment(f);
    assertThatThrownBy(
            () ->
                enrollments.enrollApplicationCourse(
                    f.institutionId(), UUID.randomUUID(), childId, request, null))
        .isInstanceOf(EnrollmentApplicationNotFoundException.class);
    assertThatThrownBy(
            () ->
                enrollments.enrollApplicationCourse(
                    f.institutionId(),
                    first.applicationId(),
                    childId,
                    new EnrollApplicationCourseRequest(
                        f.classId(),
                        List.of(new CourseScheduleAssignmentRequest(UUID.randomUUID(), null)),
                        null),
                    null))
        .isInstanceOf(EnrollmentValidationException.class);
    reject.execute(
        f.institutionId(),
        first.applicationId(),
        childId,
        new RejectEnrollmentApplicationCourseRequest("Rechazada", null),
        null);
    assertThatThrownBy(() -> enroll(f, first)).isInstanceOf(EnrollmentValidationException.class);
    assertThat(status(first)).isEqualTo("REJECTED");
  }

  @Test
  void teacherAndStudentQueriesArePersonalAndYearClosureReleasesAssignments() {
    final var f = fixture(false);
    final var request = approved(f, "00006001");
    final var enrollment = enroll(f, request);
    final var teachers =
        tx(
            () -> {
              final var institution = em.find(Institution.class, f.institutionId());
              final var owner = persist(InstitutionalTestData.person(institution, "00006002"));
              final var other = persist(InstitutionalTestData.person(institution, "00006003"));
              assignRole.execute(owner, SystemRoleCode.TEACHER, false);
              assignRole.execute(other, SystemRoleCode.TEACHER, false);
              persist(
                  CourseClassTeacher.create(
                      institution, em.find(CourseClass.class, f.classId()), owner));
              return List.of(owner.getId(), other.getId());
            });
    assertThat(teaching.list(f.institutionId(), teachers.getFirst(), PageRequest.of(0, 20)).items())
        .hasSize(1);
    assertThat(teaching.list(f.institutionId(), teachers.getLast(), PageRequest.of(0, 20)).items())
        .isEmpty();
    assertThat(
            teaching
                .listEnrollments(
                    f.institutionId(), teachers.getFirst(), f.classId(), PageRequest.of(0, 20))
                .items())
        .extracting(mappedCourseEnrollmentResponse -> mappedCourseEnrollmentResponse.id())
        .containsExactly(enrollment.id());
    assertThatThrownBy(
            () ->
                teaching.listEnrollments(
                    f.institutionId(), teachers.getLast(), f.classId(), PageRequest.of(0, 20)))
        .isInstanceOf(EnrollmentValidationException.class)
        .hasMessage(EnrollmentMessages.COURSE_CLASS_INVALID);
    assertThat(
            enrollments
                .listOwn(f.institutionId(), teachers.getLast(), null, null, PageRequest.of(0, 20))
                .items())
        .isEmpty();
    assertThat(
            enrollments
                .listOwn(UUID.randomUUID(), request.personId(), null, null, PageRequest.of(0, 20))
                .items())
        .isEmpty();
    closeYear.execute(
        f.institutionId(), f.yearId(), new AcademicYearStatusRequest(AcademicYearStatus.CLOSED));
    final var closed = enrollments.get(f.institutionId(), enrollment.id());
    assertThat(closed.status()).isEqualTo(CourseEnrollmentStatus.COMPLETED);
    assertThat(closed.academicStatus()).isEqualTo(AcademicEnrollmentStatus.PENDING_RESULT);
    assertThat(closed.schedules()).allMatch(value -> value.releasedAt() != null);
  }

  @Test
  void courseAndDatabaseConstraintsRejectForeignContextAndDuplicateAssignments() {
    final var f = fixture(true);
    final var foreign = fixture(false);
    final var request = draft(f, "00007001");
    assertThatThrownBy(() -> select(request, foreign.courseId()))
        .isInstanceOf(EnrollmentValidationException.class);
    final var enrollment = enroll(f, approved(f, "00007002"));
    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    "UPDATE course_enrollments SET course_class_id = ? WHERE course_enrollment_id = ?",
                    foreign.classId(),
                    enrollment.id()))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    "UPDATE course_enrollments SET enrollment_application_course_id = NULL WHERE course_enrollment_id = ?",
                    enrollment.id()))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    "UPDATE courses SET instrument_id = NULL WHERE course_id = ?", f.courseId()))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    "UPDATE course_enrollment_schedules SET start_time = '09:00' WHERE course_enrollment_id = ?",
                    enrollment.id()))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                replaceClasses.execute(
                    f.institutionId(), f.courseId(), new ReplaceCourseClassesRequest(List.of())))
        .isInstanceOf(EnrollmentValidationException.class);
    assertThat(enrollments.get(f.institutionId(), enrollment.id()).schedules()).hasSize(1);
  }

  @Test
  void databaseRejectsSlotsOutsideScheduleOrMisalignedWithPeriod() {
    final var f = fixture(true);
    final var slotId =
        options
            .execute(f.institutionId(), f.courseId())
            .classes()
            .getFirst()
            .days()
            .getFirst()
            .schedules()
            .getFirst()
            .individualSlots()
            .getFirst()
            .id();
    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    "UPDATE course_individual_slots SET start_time = '11:00', end_time = '11:30' WHERE course_individual_slot_id = ?",
                    slotId))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("Individual slot does not match its schedule");
    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    "UPDATE course_individual_slots SET start_time = '10:15', end_time = '10:45' WHERE course_individual_slot_id = ?",
                    slotId))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("Individual slot does not match its schedule");
    assertThat(slotCount(f)).isEqualTo(2L);
  }

  @Test
  void closedPeriodBlocksSubmissionAndWrongYearCourseCannotBeSelected() {
    final var f = fixture(false);
    final var request = draft(f, "00008001");
    final var nextYearCourse =
        tx(
            () -> {
              final var institution = em.find(Institution.class, f.institutionId());
              final var year =
                  persist(
                      AcademicYear.create(
                          institution,
                          2027,
                          LocalDate.of(2027, 1, 1),
                          LocalDate.of(2027, 12, 31),
                          LocalDate.of(2027, 1, 1)));
              final var previous = em.find(Course.class, f.courseId());
              return persist(Course.create(institution, previous.getStudyPlanSpace(), year, null))
                  .getId();
            });
    assertThatThrownBy(() -> select(request, nextYearCourse))
        .isInstanceOf(EnrollmentValidationException.class);
    select(request, f.courseId());
    applications.updateDraft(
        request.personId(),
        request.applicationId(),
        new UpdateEnrollmentDraftRequest(
            EnrollmentDraftData.builder()
                .academicBackground(
                    AcademicBackgroundDto.builder()
                        .currentlyStudying(false)
                        .educationLevel(EducationLevel.SECONDARY)
                        .schoolOrigin("Colegio")
                        .secondaryCompleted(true)
                        .build())
                .preference(
                    PreferenceDto.builder()
                        .preferredShift("MORNING")
                        .allowsImageUse(false)
                        .isReenrolling(false)
                        .build())
                .build(),
            revision(request)));
    jdbcTemplate.update(
        "UPDATE enrollment_periods SET end_date = CURRENT_TIMESTAMP - interval '1 minute' WHERE enrollment_period_id = ?",
        f.periodId());
    assertThatThrownBy(
            () ->
                applications.submitApplication(
                    request.personId(), request.applicationId(), revision(request)))
        .isInstanceOf(EnrollmentPeriodClosedException.class);
    assertThat(status(request)).isEqualTo("PENDING");
  }

  @Test
  void teacherHttpAccessDoesNotGrantAdministrationAndRejectsOtherInstitutions() throws Exception {
    final var f = fixture(false);
    final var enrollment = enroll(f, approved(f, "00009002"));
    final var teacher =
        tx(
            () -> {
              final var institution = em.find(Institution.class, f.institutionId());
              final var person = persist(InstitutionalTestData.person(institution, "00009001"));
              assignRole.execute(person, SystemRoleCode.TEACHER, false);
              persist(
                  CourseClassTeacher.create(
                      institution, em.find(CourseClass.class, f.classId()), person));
              return person.getId();
            });
    final var authentication =
        authenticateInstitutionalSession(f.institutionId(), teacher, "00009001");
    try {
      http.perform(
              MockMvcRequestBuilders.get(
                      "/api/v1/institutions/{id}/teacher/classes", f.institutionId())
                  .with(authentication(authentication)))
          .andExpect(MockMvcResultMatchers.status().isOk())
          .andExpect(MockMvcResultMatchers.jsonPath("$.items.length()").value(1));
      http.perform(
              MockMvcRequestBuilders.get(
                      "/api/v1/institutions/{id}/course-enrollments", f.institutionId())
                  .with(authentication(authentication)))
          .andExpect(MockMvcResultMatchers.status().isForbidden());
      final String detail =
          "/api/v1/institutions/{id}/teacher/classes/{classId}/enrollments/{enrollmentId}";
      http.perform(
              MockMvcRequestBuilders.get(detail, f.institutionId(), f.classId(), enrollment.id())
                  .with(authentication(authentication)))
          .andExpect(MockMvcResultMatchers.status().isOk())
          .andExpect(MockMvcResultMatchers.jsonPath("$.id").value(enrollment.id().toString()));
      http.perform(
              MockMvcRequestBuilders.get(
                      detail + "/history", f.institutionId(), f.classId(), enrollment.id())
                  .with(authentication(authentication)))
          .andExpect(MockMvcResultMatchers.status().isOk());
      http.perform(
              MockMvcRequestBuilders.get(
                      detail, f.institutionId(), UUID.randomUUID(), enrollment.id())
                  .with(authentication(authentication)))
          .andExpect(MockMvcResultMatchers.status().isForbidden());
      http.perform(
              MockMvcRequestBuilders.patch(
                      detail + "/academic-status",
                      f.institutionId(),
                      UUID.randomUUID(),
                      enrollment.id())
                  .with(authentication(authentication))
                  .contentType("application/json")
                  .content("{\"status\":\"PASSED\",\"reason\":\"Resultado\"}"))
          .andExpect(MockMvcResultMatchers.status().isForbidden());
      http.perform(
              MockMvcRequestBuilders.patch(
                      detail + "/academic-status", f.institutionId(), f.classId(), enrollment.id())
                  .with(authentication(authentication))
                  .contentType("application/json")
                  .content("{\"status\":\"PASSED\",\"reason\":\"Resultado\"}"))
          .andExpect(MockMvcResultMatchers.status().isOk())
          .andExpect(MockMvcResultMatchers.jsonPath("$.academicStatus").value("PASSED"));
      http.perform(
              MockMvcRequestBuilders.get(
                      "/api/v1/institutions/{id}/teacher/classes", UUID.randomUUID())
                  .with(authentication(authentication)))
          .andExpect(MockMvcResultMatchers.status().isForbidden());
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  @Test
  void simultaneousParentApprovalsAssignDistinctWaitlistNumbersWithoutEnrolling() throws Exception {
    final var f = fixture(false);
    enroll(f, approved(f, "00010001"));
    final var first = submitted(f, "00010002");
    final var second = submitted(f, "00010003");
    final var start = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      final var futures =
          List.of(first, second).stream()
              .map(
                  request ->
                      executor.submit(
                          () -> {
                            start.await();
                            authenticatePlatformAdministrator();
                            try {
                              return approve.execute(
                                  f.institutionId(), request.applicationId(), null);
                            } finally {
                              SecurityContextHolder.clearContext();
                            }
                          }))
              .toList();
      start.countDown();
      for (final var future : futures) {
        future.get(20, TimeUnit.SECONDS);
      }
    }
    assertThat(waitlist.execute(f.institutionId(), f.courseId()))
        .extracting(
            mappedCourseWaitlistEntryResponse -> mappedCourseWaitlistEntryResponse.waitlistNumber())
        .containsExactly(1, 2);
    assertThat(
            enrollments
                .listOwn(f.institutionId(), first.personId(), null, null, PageRequest.of(0, 20))
                .items())
        .isEmpty();
    assertThat(
            enrollments
                .listOwn(f.institutionId(), second.personId(), null, null, PageRequest.of(0, 20))
                .items())
        .isEmpty();
  }

  @Test
  void replacingUnassignedClassesRebuildsPrecalculatedSlotsWithoutForeignKeyFailures() {
    final var f = fixture(true);
    final var teacher =
        tx(
            () -> {
              final var person =
                  persist(
                      InstitutionalTestData.person(
                          em.find(Institution.class, f.institutionId()), "00011001"));
              assignRole.execute(person, SystemRoleCode.TEACHER, false);
              return person.getId();
            });
    assertThatThrownBy(
            () ->
                replaceClasses.execute(
                    f.institutionId(),
                    f.courseId(),
                    new ReplaceCourseClassesRequest(
                        List.of(
                            new CourseClassRequest(
                                List.of(teacher),
                                List.of(
                                    new CourseClassDayRequest(
                                        CourseDay.TUESDAY,
                                        null,
                                        30,
                                        List.of(
                                            new CourseClassScheduleRequest(
                                                LocalTime.of(23, 0),
                                                LocalTime.of(23, 30, 30))))))))))
        .isInstanceOf(AcademicValidationException.class);
    assertThat(options.execute(f.institutionId(), f.courseId()).classes())
        .extracting(
            mappedCourseEnrollmentClassOptionResponse ->
                mappedCourseEnrollmentClassOptionResponse.id())
        .containsExactly(f.classId());
    assertThat(slotCount(f)).isEqualTo(2L);

    final var result =
        replaceClasses.execute(
            f.institutionId(),
            f.courseId(),
            new ReplaceCourseClassesRequest(
                List.of(
                    new CourseClassRequest(
                        List.of(teacher),
                        List.of(
                            new CourseClassDayRequest(
                                CourseDay.TUESDAY,
                                null,
                                30,
                                List.of(
                                    new CourseClassScheduleRequest(
                                        LocalTime.of(14, 0), LocalTime.of(16, 0)))))))));
    assertThat(result.classes()).hasSize(1);
    assertThat(result.classes().getFirst().id()).isNotEqualTo(f.classId());
    assertThat(slotCount(f)).isEqualTo(4L);
    assertThat(
            options
                .execute(f.institutionId(), f.courseId())
                .classes()
                .getFirst()
                .days()
                .getFirst()
                .schedules()
                .getFirst()
                .individualSlots())
        .hasSize(4)
        .allMatch(
            mappedCourseIndividualSlotOptionResponse ->
                mappedCourseIndividualSlotOptionResponse.available());
  }

  private List<CourseEnrollmentResponse> race(Fixture f, Request first, Request second)
      throws Exception {
    final var start = new CountDownLatch(1);
    try (var executor = Executors.newFixedThreadPool(2)) {
      final var futures =
          List.of(first, second).stream()
              .map(
                  request ->
                      executor.submit(
                          () -> {
                            start.await();
                            authenticatePlatformAdministrator();
                            try {
                              return enroll(f, request);
                            } catch (EnrollmentValidationException expected) {
                              return null;
                            } finally {
                              SecurityContextHolder.clearContext();
                            }
                          }))
              .toList();
      start.countDown();
      final var winners = new ArrayList<CourseEnrollmentResponse>();
      for (var future : futures) {
        final var response = future.get(20, TimeUnit.SECONDS);
        if (response != null) {
          winners.add(response);
        }
      }
      return winners;
    }
  }

  private CourseEnrollmentResponse enroll(Fixture f, Request request) {
    return enrollments.enrollApplicationCourse(
        f.institutionId(), request.applicationId(), childId(request), assignment(f), null);
  }

  private EnrollApplicationCourseRequest assignment(Fixture f) {
    final var day =
        options.execute(f.institutionId(), f.courseId()).classes().getFirst().days().getFirst();
    final var schedule = day.schedules().getFirst();
    final var slot =
        schedule.individualSlots().isEmpty() ? null : schedule.individualSlots().getFirst().id();
    return new EnrollApplicationCourseRequest(
        f.classId(), List.of(new CourseScheduleAssignmentRequest(schedule.id(), slot)), null);
  }

  private UUID childId(Request request) {
    return tx(
        () ->
            em.find(EnrollmentApplication.class, request.applicationId())
                .getCourseSelections()
                .getFirst()
                .getId());
  }

  private long revision(Request request) {
    return requireNonNull(
        jdbcTemplate.queryForObject(
            "SELECT draft_revision FROM enrollment_applications WHERE enrollment_application_id = ?",
            Long.class,
            request.applicationId()));
  }

  private String status(Request request) {
    return tx(
        () ->
            em.find(EnrollmentApplication.class, request.applicationId())
                .getCourseSelections()
                .getFirst()
                .getStatus()
                .name());
  }

  private Long slotCount(Fixture f) {
    return requireNonNull(
        jdbcTemplate.queryForObject(
            "SELECT count(*) FROM course_individual_slots WHERE institution_id = ?",
            Long.class,
            f.institutionId()));
  }

  private Request approved(Fixture f, String document) {
    final var request = submitted(f, document);
    approve.execute(f.institutionId(), request.applicationId(), null);
    return request;
  }

  private Request submitted(Fixture f, String document) {
    final var request = draft(f, document);
    select(request, f.courseId());
    completeDraft(request);
    applications.submitApplication(request.personId(), request.applicationId(), revision(request));
    return request;
  }

  private void completeDraft(Request request) {
    applications.updateDraft(
        request.personId(),
        request.applicationId(),
        new UpdateEnrollmentDraftRequest(
            EnrollmentDraftData.builder()
                .academicBackground(
                    AcademicBackgroundDto.builder()
                        .currentlyStudying(false)
                        .educationLevel(EducationLevel.SECONDARY)
                        .schoolOrigin("Colegio")
                        .secondaryCompleted(true)
                        .build())
                .preference(
                    PreferenceDto.builder()
                        .preferredShift("MORNING")
                        .allowsImageUse(false)
                        .isReenrolling(false)
                        .build())
                .build(),
            revision(request)));
  }

  private void select(Request request, UUID courseId) {
    applications.updateDraft(
        request.personId(),
        request.applicationId(),
        new UpdateEnrollmentDraftRequest(
            EnrollmentDraftData.builder()
                .courses(List.of(new CourseSelectionDto(courseId, null)))
                .build(),
            revision(request)));
  }

  private Request draft(Fixture f, String document) {
    return tx(
        () -> {
          final var institution = em.find(Institution.class, f.institutionId());
          final var person =
              persist(
                  InstitutionalTestData.person(institution, document, LocalDate.of(2000, 1, 1)));
          assignRole.execute(person, SystemRoleCode.APPLICANT, false);
          final var app =
              persist(
                  EnrollmentApplication.createForTrainingPath(
                      institution,
                      person,
                      em.find(TrainingPath.class, f.pathId()),
                      em.find(AcademicYear.class, f.yearId()),
                      em.find(EnrollmentPeriod.class, f.periodId())));
          return new Request(app.getId(), person.getId());
        });
  }

  private Fixture fixture(boolean individual) {
    return tx(
        () -> {
          final var institution =
              InstitutionalTestData.createInstitution(em, "flow-" + UUID.randomUUID());
          roles.provision(institution);
          final var path = persist(TrainingPath.create(institution, "Trayecto", null));
          final var plan =
              persist(StudyPlan.create(institution, path, "Plan", LocalDate.of(2026, 1, 1), null));
          plan.activate();
          final var space =
              persist(
                  AcademicSpace.create(
                      institution,
                      "Curso",
                      null,
                      AcademicSpaceType.SUBJECT,
                      individual ? AcademicSpaceFormat.INDIVIDUAL : AcademicSpaceFormat.GRUPAL,
                      individual));
          final var placement =
              persist(
                  StudyPlanSpace.create(
                      institution,
                      plan,
                      space,
                      null,
                      RequirementType.REQUIRED,
                      1,
                      ApprovalMode.PROMOTION));
          final var year =
              persist(
                  AcademicYear.create(
                      institution,
                      2026,
                      LocalDate.of(2026, 1, 1),
                      LocalDate.of(2026, 12, 31),
                      LocalDate.of(2026, 1, 1)));
          year.transitionTo(AcademicYearStatus.ACTIVE);
          final var instrument =
              individual
                  ? persist(Instrument.create(institution, "Guitarra", null, InstrumentIcon.GUITAR))
                  : null;
          final var course = persist(Course.create(institution, placement, year, instrument));
          final var courseClass = persist(CourseClass.create(institution, course, 1));
          final var day =
              persist(
                  CourseClassDay.create(
                      institution,
                      courseClass,
                      CourseDay.MONDAY,
                      individual ? 2 : 1,
                      individual ? 30 : null));
          final var schedule =
              persist(
                  CourseClassSchedule.create(
                      institution, day, LocalTime.of(10, 0), LocalTime.of(11, 0)));
          slots.createFor(schedule);
          final var period =
              persist(
                  EnrollmentPeriod.builder()
                      .institution(institution)
                      .academicYear(year)
                      .name("Ingreso")
                      .startDate(Instant.now().minusSeconds(3600))
                      .endDate(Instant.now().plusSeconds(3600))
                      .status(EnrollmentPeriodStatus.OPEN)
                      .build());
          em.flush();
          period.markScopeConfigured();
          final var offering = EnrollmentPeriodOffering.create(period, plan);
          offering.selectLevels(List.of(), true);
          period.getOfferings().add(offering);
          persist(offering);
          return new Fixture(
              institution.getId(),
              path.getId(),
              year.getId(),
              course.getId(),
              courseClass.getId(),
              period.getId());
        });
  }

  private Fixture addCourse(Fixture context, boolean individual, String name, int displayOrder) {
    return tx(
        () -> {
          final var previous = em.find(Course.class, context.courseId());
          final var institution = previous.getInstitution();
          final var space =
              persist(
                  AcademicSpace.create(
                      institution,
                      name,
                      null,
                      AcademicSpaceType.SUBJECT,
                      individual ? AcademicSpaceFormat.INDIVIDUAL : AcademicSpaceFormat.GRUPAL,
                      individual));
          final var placement =
              persist(
                  StudyPlanSpace.create(
                      institution,
                      previous.getStudyPlanSpace().getStudyPlan(),
                      space,
                      null,
                      RequirementType.REQUIRED,
                      displayOrder,
                      ApprovalMode.PROMOTION));
          final var instrument =
              individual
                  ? persist(Instrument.create(institution, name, null, InstrumentIcon.MUSIC))
                  : null;
          final var course =
              persist(
                  Course.create(
                      institution,
                      placement,
                      requireNonNull(previous.getAcademicYear()),
                      instrument));
          final var courseClass = persist(CourseClass.create(institution, course, 1));
          final var day =
              persist(
                  CourseClassDay.create(
                      institution,
                      courseClass,
                      CourseDay.MONDAY,
                      individual ? 2 : 1,
                      individual ? 30 : null));
          final var schedule =
              persist(
                  CourseClassSchedule.create(
                      institution, day, LocalTime.of(10, 0), LocalTime.of(11, 0)));
          slots.createFor(schedule);
          return new Fixture(
              context.institutionId(),
              context.pathId(),
              context.yearId(),
              course.getId(),
              courseClass.getId(),
              context.periodId());
        });
  }

  private <T> T tx(Supplier<T> action) {
    return new TransactionTemplate(transactions).execute(status -> action.get());
  }

  private <T> T persist(T entity) {
    em.persist(entity);
    return entity;
  }

  private record Fixture(
      UUID institutionId, UUID pathId, UUID yearId, UUID courseId, UUID classId, UUID periodId) {}

  private record Request(UUID applicationId, UUID personId) {}
}
