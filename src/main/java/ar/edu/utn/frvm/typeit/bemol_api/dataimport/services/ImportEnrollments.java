package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseClassRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview.RowAction;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.services.ImportWorkbook.InputRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentMessages;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentGradeRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.CourseEnrollmentScheduleRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CourseScheduleAssignmentRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CreateCourseEnrollmentGradeRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ImportedEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.AcademicEligibilityService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentAvailability;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentGradeImport;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentSchedules;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CreateCourseEnrollmentUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.StudentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.StudentRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ImportEnrollments {
  private final ImportPeople people;
  private final StudentRepository students;
  private final CourseEnrollmentGradeRepository grades;
  private final CourseEnrollmentGradeImport gradeImport;
  private final ScopedAuthorizationService authorization;
  private final ImportCatalog catalog;
  private final CourseRepository courses;
  private final CourseClassRepository classes;
  private final CourseEnrollmentRepository enrollments;
  private final CourseEnrollmentScheduleRepository persistedSchedules;
  private final CourseEnrollmentSchedules schedules;
  private final AcademicEligibilityService eligibility;
  private final CourseEnrollmentAvailability availability;
  private final CreateCourseEnrollmentUseCase creator;

  private record EnrollmentKey(String student, UUID course) {}

  private record Details(
      ImportedEnrollmentStatus status, List<CreateCourseEnrollmentGradeRequest> grades) {}

  private Map<String, Student> studentOptions(UUID institution, List<InputRow> rows) {
    var legacy = people.registry(institution, rows);
    var byLabel = new HashMap<String, Student>();
    for (var person : legacy.people().values()) {
      var student = legacy.students().get(person.getId());
      if (student != null) {
        byLabel.put(person.getDocumentNumber(), student);
      }
    }
    var ids =
        rows.stream()
            .map(row -> ImportCatalog.labelId(row.value(0)))
            .filter(Objects::nonNull)
            .distinct()
            .toList();
    if (!ids.isEmpty()) {
      students
          .findByInstitution_IdAndIdInAndPerson_DeletedFalse(institution, ids)
          .forEach(student -> byLabel.put(ImportCatalog.studentLabel(student), student));
    }
    return byLabel;
  }

  Set<UUID> courseIds(List<InputRow> rows) {
    return rows.stream()
        .map(row -> ImportCatalog.labelId(row.value(1)))
        .filter(Objects::nonNull)
        .collect(Collectors.toCollection(TreeSet::new));
  }

  void lockCourses(UUID institution, List<InputRow> rows) {
    for (var id : courseIds(rows)) {
      courses.findByIdAndInstitution_IdForUpdate(id, institution);
    }
  }

  void requireCurrentScope(UUID institution, List<InputRow> rows) {
    var scope = catalog.enrollmentAccess();
    for (var id : courseIds(rows)) {
      var course = courses.findByIdAndInstitution_Id(id, institution).orElse(null);
      if (course == null || !scope.includes(course.getTrainingPathId())) {
        throw new AccessDeniedException("No tenés permisos para todas las cursadas del lote.");
      }
    }
  }

  void plan(UUID institution, UUID actor, List<InputRow> rows, ImportBatch batch) {
    var registry = studentOptions(institution, rows);
    var options = new HashMap<UUID, ImportCatalog.CourseOptions>();
    var duplicates = new HashMap<EnrollmentKey, List<Integer>>();
    for (var row : rows) {
      var courseId = ImportCatalog.labelId(row.value(1));
      if (courseId != null) {
        var key = new EnrollmentKey(row.value(0), courseId);
        duplicates.computeIfAbsent(key, id -> new ArrayList<>()).add(row.number());
      }
    }
    var projection = availability.project(institution);
    var scope = catalog.enrollmentAccess();
    for (var row : rows) {
      var courseId = ImportCatalog.labelId(row.value(1));
      var repeated = duplicates.get(new EnrollmentKey(row.value(0), courseId));
      if (repeated != null && repeated.size() > 1) {
        batch.issue(
            row.number(),
            1,
            "DUPLICATE_ENROLLMENT",
            "Estudiante y curso repetidos en las filas "
                + ImportBatch.duplicateRows(repeated)
                + ".");
      }
      if (!batch.rejected(row.number())) {
        planRow(institution, actor, row, batch, registry, options, scope, projection);
      }
    }
  }

  private void planRow(
      UUID institution,
      UUID actor,
      InputRow row,
      ImportBatch batch,
      Map<String, Student> registry,
      Map<UUID, ImportCatalog.CourseOptions> options,
      PermissionAccess scope,
      CourseEnrollmentAvailability.BatchProjection projection) {
    var status =
        ImportedEnrollmentStatus.fromLabel(row.value(ImportType.STATUS_COLUMN)).orElse(null);
    if (status == null) {
      batch.issue(
          row.number(),
          ImportType.STATUS_COLUMN,
          "INVALID_STATUS",
          "Elegí un estado de cursada de la plantilla.");
      return;
    }
    var student = registry.get(row.value(0));
    if (student == null || !status.isHistorical() && student.getStatus() != StudentStatus.ACTIVE) {
      batch.issue(
          row.number(),
          0,
          "STUDENT_NOT_FOUND",
          "Seleccioná un estudiante de la institución. Para cursadas en curso, debe estar activo.");
      return;
    }
    var courseId = ImportCatalog.labelId(row.value(1));
    var courseOption =
        courseId == null
            ? null
            : options.computeIfAbsent(
                courseId,
                id ->
                    courses
                        .findByIdAndInstitution_Id(id, institution)
                        .filter(course -> course.isActive() || course.isClosed())
                        .filter(course -> scope.includes(course.getTrainingPathId()))
                        .map(catalog::options)
                        .orElse(null));
    if (courseOption == null || !courseOption.label().equals(row.value(1))) {
      batch.issue(
          row.number(),
          1,
          "INVALID_COURSE",
          "El curso no está vigente o disponible. Descargá una plantilla nueva.");
      return;
    }

    var course = courseOption.course();
    if (!status.isHistorical() && !course.isActive()) {
      batch.issue(
          row.number(), 1, "COURSE_NOT_ACTIVE", "Las cursadas en curso requieren un curso activo.");
      return;
    }
    var requestedGrades = ImportGradeColumns.read(row, batch);
    if (!allowedDetails(row, batch, course, status, requestedGrades)) {
      return;
    }
    var details = new Details(status, requestedGrades);

    var classId = ImportCatalog.labelId(row.value(2));
    var classOption = courseOption.classes().get(classId);
    if (classOption == null || !classOption.label().equals(row.value(2))) {
      batch.issue(
          row.number(), 2, "INVALID_CLASS", "Elegí una clase vigente que pertenezca al curso.");
      return;
    }
    var requested = requests(row, batch, classOption, status.isHistorical());
    if (batch.rejected(row.number())) {
      return;
    }

    var courseClass =
        classes.findByIdAndCourseIdAndInstitutionId(classId, courseId, institution).orElse(null);
    if (courseClass == null) {
      batch.issue(row.number(), 2, "INVALID_CLASS", "La clase dejó de estar disponible.");
      return;
    }
    try {
      var resolved =
          requested.isEmpty()
              ? List.<CourseEnrollmentSchedules.Assignment>of()
              : schedules.resolve(course, courseClass, requested);
      var prior =
          enrollments
              .findByStudentAndCourseAndStatus(
                  institution, student.getId(), courseId, CourseEnrollmentStatus.ENROLLED)
              .orElse(null);
      if (status.isHistorical() && prior == null) {
        var historical =
            enrollments.findByInstitution_IdAndStudent_IdAndCourse_Id(
                institution, student.getId(), courseId);
        if (historical.size() > 1) {
          batch.issue(
              row.number(),
              1,
              "ENROLLMENT_CONFLICT",
              "Hay más de una cursada histórica para ese estudiante y curso.");
          return;
        }
        prior = historical.isEmpty() ? null : historical.getFirst();
      }
      if (prior != null) {
        planReuse(row, batch, courseClass, resolved, prior, details);
      } else {
        planCreation(
            institution,
            actor,
            row,
            batch,
            student,
            course,
            courseClass,
            resolved,
            projection,
            details);
      }
    } catch (EnrollmentValidationException exception) {
      var code =
          switch (exception.getMessage()) {
            case EnrollmentMessages.COURSE_CAPACITY_EXCEEDED -> "CAPACITY_EXCEEDED";
            case EnrollmentMessages.COURSE_ASSIGNMENT_CONFLICT -> "SCHEDULE_CONFLICT";
            default -> "INVALID_ASSIGNMENT";
          };
      batch.issue(row.number(), 3, code, exception.getMessage());
    }
  }

  private List<CourseScheduleAssignmentRequest> requests(
      InputRow row, ImportBatch batch, ImportCatalog.ClassOptions option, boolean historical) {
    var requested = new ArrayList<CourseScheduleAssignmentRequest>();
    for (int column = 3; column < ImportType.STATUS_COLUMN; column++) {
      String value = row.value(column);
      if (value.isEmpty() && (historical || column > 3)) {
        continue;
      }
      var assignment = option.assignments().get(value);
      if (assignment == null) {
        batch.issue(
            row.number(),
            column,
            "INVALID_ASSIGNMENT",
            "Elegí una asignación vigente de la clase seleccionada.");
      } else {
        requested.add(assignment);
      }
    }
    return requested;
  }

  private void planReuse(
      InputRow row,
      ImportBatch batch,
      CourseClass courseClass,
      List<CourseEnrollmentSchedules.Assignment> resolved,
      CourseEnrollment prior,
      Details details) {
    var current =
        persistedSchedules.findByCourseEnrollment_Id(prior.getId()).stream()
            .filter(value -> (value.getReleasedAt() != null) == details.status().isHistorical())
            .map(
                value ->
                    assignmentKey(
                        value.getSchedule().getId(),
                        value.getIndividualSlot() == null
                            ? null
                            : value.getIndividualSlot().getId(),
                        value.getDayOfWeek(),
                        value.getStartTime(),
                        value.getEndTime()))
            .sorted()
            .toList();
    var expected = resolved.stream().map(this::assignmentKey).sorted().toList();
    boolean unchangedAssignments =
        details.status().isHistorical() && expected.isEmpty() || current.equals(expected);
    if (!details.status().matches(prior)
        || !prior.getCourseClass().getId().equals(courseClass.getId())
        || !unchangedAssignments
        || !sameGrades(prior, details)) {
      batch.issue(
          row.number(),
          2,
          "ENROLLMENT_CONFLICT",
          "La cursada existente tiene otro estado, clase, horario o notas.");
      return;
    }
    batch.count("enrollmentsReused", 1);
    batch.accept(
        row,
        RowAction.REUSE_ENROLLMENT,
        row.number()
            + ":"
            + prior.getId()
            + ":"
            + prior.getVersion()
            + ":"
            + courseState(prior.getCourse())
            + ":"
            + expected);
  }

  private void planCreation(
      UUID institution,
      UUID actor,
      InputRow row,
      ImportBatch batch,
      Student student,
      Course course,
      CourseClass courseClass,
      List<CourseEnrollmentSchedules.Assignment> resolved,
      CourseEnrollmentAvailability.BatchProjection projection,
      Details details) {
    var requirements = List.<String>of();
    var occupancy = List.<Integer>of();
    if (!details.status().isHistorical()) {
      var eligible = eligibility.evaluate(institution, student.getPerson().getId(), course);
      if (!eligible.eligible()) {
        batch.issue(
            row.number(),
            1,
            "ACADEMIC_REQUIREMENTS",
            EnrollmentMessages.ACADEMIC_REQUIREMENTS_PENDING);
        return;
      }
      occupancy = projection.reserve(student, course, resolved);
      requirements =
          eligible.requirements().stream()
              .map(
                  requirement ->
                      requirement.prerequisiteId()
                          + ":"
                          + requirement.studyPlanSpaceId()
                          + ":"
                          + requirement.requiredCondition()
                          + ":"
                          + requirement.evidence().stream().sorted().toList())
              .sorted()
              .toList();
    }
    var capacity = resolved.stream().map(value -> value.day().getCapacity()).toList();
    var assignmentState = resolved.stream().map(this::assignmentKey).toList();
    batch.accept(
        row,
        RowAction.CREATE_ENROLLMENT,
        row.number()
            + ":"
            + student.getId()
            + ":"
            + student.getUpdatedAt()
            + ":"
            + courseState(course)
            + ":"
            + courseClass.getId()
            + ":"
            + assignmentState
            + ":"
            + requirements
            + ":"
            + occupancy
            + ":"
            + capacity);
    batch.count("enrollmentsCreated", 1);
    batch.count("assignmentsCreated", resolved.size());
    batch.count("gradesCreated", details.grades().size());
    if (!details.status().isHistorical()) {
      batch.coursesToUpdate.add(course.getId());
    }
    batch.changes.add(
        tenant -> {
          var enrollment =
              creator.imported(
                  tenant, student, course, courseClass, resolved, details.status(), actor);
          gradeImport.register(
              enrollment, details.grades(), details.status().isHistorical(), actor);
        });
  }

  private boolean allowedDetails(
      InputRow row,
      ImportBatch batch,
      Course course,
      ImportedEnrollmentStatus status,
      List<CreateCourseEnrollmentGradeRequest> requested) {
    var path = course.getTrainingPathId();
    if (status.isHistorical()) {
      var permission =
          switch (status) {
            case WITHDRAWN, ADMINISTRATIVELY_WITHDRAWN -> PermissionCode.COURSE_ENROLLMENT_WITHDRAW;
            default -> PermissionCode.COURSE_ENROLLMENT_ACADEMIC_STATUS_UPDATE;
          };
      if (!authorization.access(permission).includes(path)) {
        batch.issue(
            row.number(),
            ImportType.STATUS_COLUMN,
            "FORBIDDEN_STATUS",
            "No tenés permiso para cargar este estado en el trayecto del curso.");
      }
    }
    if (!requested.isEmpty()
        && (!authorization.access(PermissionCode.COURSE_ENROLLMENT_GRADE_CREATE).includes(path)
            || status.isHistorical()
                && !authorization
                    .access(PermissionCode.COURSE_ENROLLMENT_GRADE_PUBLISH)
                    .includes(path))) {
      batch.issue(
          row.number(),
          ImportType.FIRST_EVALUATION_COLUMN,
          "FORBIDDEN_GRADE",
          "No tenés permiso para importar estas notas en el trayecto del curso.");
    }
    return !batch.rejected(row.number());
  }

  private boolean sameGrades(CourseEnrollment enrollment, Details details) {
    if (details.grades().isEmpty()) {
      return true;
    }
    var current = grades.findByEnrollment(enrollment.getInstitution().getId(), enrollment.getId());
    return details.grades().stream()
        .allMatch(
            request ->
                current.stream()
                    .anyMatch(
                        grade -> {
                          var title = grade.getEvaluation();
                          var value = grade.getValue();
                          if (details.status().isHistorical()) {
                            title = grade.getPublishedEvaluation();
                            value = grade.getPublishedValue();
                          }
                          return title != null
                              && value != null
                              && ImportGradeColumns.key(title)
                                  .equals(ImportGradeColumns.key(request.evaluation()))
                              && value.compareTo(request.value()) == 0;
                        }));
  }

  private String courseState(Course course) {
    var year = course.getAcademicYear();
    return course.getId()
        + ":"
        + course.getUpdatedAt()
        + ":"
        + year.getStartDate()
        + ":"
        + year.getEndDate();
  }

  private String assignmentKey(CourseEnrollmentSchedules.Assignment assignment) {
    return assignmentKey(
        assignment.schedule().getId(),
        assignment.slot() == null ? null : assignment.slot().getId(),
        assignment.dayOfWeek(),
        assignment.startTime(),
        assignment.endTime());
  }

  private String assignmentKey(
      UUID schedule, @Nullable UUID slot, Object day, Object start, Object end) {
    return schedule + ":" + slot + ":" + day + ":" + start + ":" + end;
  }
}
