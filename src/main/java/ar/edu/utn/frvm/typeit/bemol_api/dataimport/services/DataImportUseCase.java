package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import ar.edu.utn.frvm.typeit.bemol_api.audit.definition.AuditResource;
import ar.edu.utn.frvm.typeit.bemol_api.audit.enums.AuditOrigin;
import ar.edu.utn.frvm.typeit.bemol_api.audit.services.AuditEventRecorder;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.entities.ImportReceipt;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.exceptions.DataImportException;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.interfaces.ImportReceiptRepository;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportResult;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentContext;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.EnrollmentApplicationCourseApprovalService;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.audit.InstitutionalAuditAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DataImportUseCase {
  private static final Duration VALIDATION_TTL = Duration.ofMinutes(30);
  private static final AuditResource AUDIT_RESOURCE =
      new AuditResource("DATA_IMPORT", "Importación masiva");

  private final DataImportAccess access;
  private final ImportWorkbook workbook;
  private final ImportCatalog catalog;
  private final ImportPeople people;
  private final ImportEnrollments enrollments;
  private final CourseEnrollmentContext enrollmentContext;
  private final EnrollmentApplicationCourseApprovalService approvals;
  private final AuditEventRecorder audit;
  private final ImportReceiptRepository receipts;
  private final StringRedisTemplate redis;
  private final Clock clock;

  @Transactional(readOnly = true)
  public byte[] template(
      ImportType type, UUID institution, @Nullable UUID path, @Nullable Integer year) {
    access.require(type, institution);
    return type == ImportType.PEOPLE_STUDENTS
        ? workbook.template(
            type,
            institution,
            clock.instant(),
            List.copyOf(catalog.countries().keySet()),
            List.of(),
            List.of())
        : workbook.template(
            type,
            institution,
            clock.instant(),
            List.of(),
            catalog.courses(institution, path, year),
            catalog.students(institution));
  }

  @Transactional(readOnly = true)
  public List<Integer> years(UUID institution) {
    access.require(ImportType.COURSE_ENROLLMENTS, institution);
    return catalog.years(institution);
  }

  @Transactional(readOnly = true)
  public ImportPreview validate(ImportType type, UUID institution, byte[] file) {
    var user = access.require(type, institution);
    var input = workbook.read(type, institution, file);
    var batch = plan(type, institution, user.actorPersonId(), input);
    UUID validation = null;
    Instant expiresAt = null;
    if (batch.issues.isEmpty()) {
      validation = UUID.randomUUID();
      expiresAt = clock.instant().plus(VALIDATION_TTL);
      var scope = scope(type, institution, user.actorPersonId(), user.personId(), digest(file));
      redis.opsForValue().set(key(validation), scope + revision(batch), VALIDATION_TTL);
    }
    return new ImportPreview(
        type.getPath(),
        ImportType.VERSION,
        validation != null,
        validation,
        expiresAt,
        batch.counts(),
        Map.copyOf(batch.entities),
        List.copyOf(batch.issues),
        validation == null ? List.of() : List.copyOf(batch.rows));
  }

  @Transactional
  public ImportResult confirm(ImportType type, UUID institution, UUID validation, byte[] file) {
    access.require(type, institution);
    var tenant = enrollmentContext.lockInstitution(institution);
    var user = access.require(type, institution);
    var hash = digest(file);
    var prior = receipts.findByValidationId(validation).orElse(null);
    if (prior != null) {
      if (!prior.matches(institution, user.actorPersonId(), user.personId(), type, hash)) {
        throw validationMismatch();
      }
      if (type == ImportType.COURSE_ENROLLMENTS) {
        enrollments.requireCurrentScope(institution, workbook.read(type, institution, file).rows());
      }
      return prior.result();
    }
    var preview = redis.opsForValue().get(key(validation));
    if (preview == null) {
      throw DataImportException.conflict(
          "VALIDATION_EXPIRED", "La validación venció. Volvé a validar el archivo.");
    }
    var scope = scope(type, institution, user.actorPersonId(), user.personId(), hash);
    if (!preview.startsWith(scope)) {
      throw validationMismatch();
    }

    var input = workbook.read(type, institution, file);
    if (type == ImportType.COURSE_ENROLLMENTS) {
      enrollments.lockCourses(institution, input.rows());
    }
    var batch = plan(type, institution, user.actorPersonId(), input);
    if (!batch.issues.isEmpty() || !preview.equals(scope + revision(batch))) {
      throw DataImportException.conflict(
          "IMPORT_STATE_CHANGED", "Los datos cambiaron. Volvé a validar el archivo.");
    }

    batch.changes.forEach(change -> change.accept(tenant));
    batch.coursesToUpdate.forEach(
        course -> approvals.reevaluateApprovedPendingForCourse(institution, course));
    var result =
        receipts
            .save(
                new ImportReceipt(
                    validation,
                    institution,
                    user.actorPersonId(),
                    user.personId(),
                    type,
                    hash,
                    clock.instant().truncatedTo(ChronoUnit.MICROS),
                    batch.entities))
            .result();
    audit.recordCurrentActor(
        tenant,
        null,
        InstitutionalAuditAction.DATA_IMPORT_COMPLETED,
        AUDIT_RESOURCE,
        result.runId(),
        AuditOrigin.administration(),
        Map.of(
            "type",
            type.getPath(),
            "entityCounts",
            result.entityCounts(),
            "status",
            result.status()));
    return result;
  }

  private ImportBatch plan(
      ImportType type, UUID institution, UUID actor, ImportWorkbook.Input input) {
    var batch = new ImportBatch(type, input);
    if (input.rows().isEmpty()) {
      return batch;
    }
    if (type == ImportType.PEOPLE_STUDENTS) {
      people.plan(institution, input.rows(), batch);
    } else {
      enrollments.plan(institution, actor, input.rows(), batch);
    }
    return batch;
  }

  private String scope(ImportType type, UUID institution, UUID actor, UUID active, String hash) {
    return institution
        + ":"
        + actor
        + ":"
        + active
        + ":"
        + type.getPath()
        + ":"
        + ImportType.VERSION
        + ":"
        + hash
        + ":";
  }

  private String key(UUID validation) {
    return "data-import:validation:" + validation;
  }

  private String revision(ImportBatch batch) {
    return digest(String.join("\n", batch.revision).getBytes(StandardCharsets.UTF_8));
  }

  private String digest(byte[] content) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private DataImportException validationMismatch() {
    return DataImportException.conflict(
        "VALIDATION_MISMATCH", "El archivo o la validación no corresponden a esta operación.");
  }
}
