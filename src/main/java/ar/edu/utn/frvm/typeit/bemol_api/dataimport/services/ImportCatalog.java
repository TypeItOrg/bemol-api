package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.COURSE_ENROLLMENT_CREATE;
import static ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode.COURSE_ENROLLMENT_IMPORT;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Course;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.CourseRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.exceptions.DataImportException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CourseScheduleAssignmentRequest;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.ListCourseEnrollmentOptionsUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Country;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.CountryRepository;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.StudentRepository;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ImportCatalog {
  private static final int COURSE_LIMIT = 500;

  private final CourseRepository courses;
  private final CountryRepository countries;
  private final StudentRepository students;
  private final ListCourseEnrollmentOptionsUseCase options;
  private final ScopedAuthorizationService access;

  public record CourseOptions(Course course, String label, Map<UUID, ClassOptions> classes) {}

  public record ClassOptions(
      String label, Map<String, CourseScheduleAssignmentRequest> assignments) {}

  Map<String, Country> countries() {
    var catalog = new LinkedHashMap<String, Country>();
    countries.findAll().stream()
        .sorted(Comparator.comparing(Country::getName))
        .forEach(
            country -> catalog.put(country.getName() + " [" + country.getIsoCode() + "]", country));
    return catalog;
  }

  List<CourseOptions> courses(
      UUID institution, @Nullable UUID trainingPath, @Nullable Integer year) {
    var paths = enrollmentAccess();
    var candidates =
        courses.findForImport(
            institution,
            trainingPath,
            year,
            paths.institutional(),
            pathIds(paths),
            PageRequest.of(0, COURSE_LIMIT + 1));
    if (candidates.size() > COURSE_LIMIT) {
      throw DataImportException.invalid(
          "CATALOG_LIMIT", "Acotá la plantilla por ciclo o trayecto.");
    }
    return candidates.stream()
        .map(this::options)
        .sorted(Comparator.comparing(CourseOptions::label))
        .toList();
  }

  List<Integer> years(UUID institution) {
    var scope = enrollmentAccess();
    return courses.findImportYears(institution, scope.institutional(), pathIds(scope));
  }

  private List<UUID> pathIds(PermissionAccess scope) {
    return scope.trainingPathIds().isEmpty()
        ? List.of(new UUID(0, 0))
        : List.copyOf(scope.trainingPathIds());
  }

  List<String> students(UUID institution) {
    return students
        .findByInstitution_IdAndPerson_DeletedFalseOrderByPerson_LastNameAscPerson_FirstNameAscIdAsc(
            institution)
        .stream()
        .map(ImportCatalog::studentLabel)
        .toList();
  }

  static String studentLabel(Student student) {
    var person = student.getPerson();
    var label = shorten(person.getLastName(), 85) + ", " + shorten(person.getFirstName(), 85);
    if (student.getFileNumber() != null && !student.getFileNumber().isBlank()) {
      label += " · Legajo " + student.getFileNumber();
    }
    return label + " [" + student.getId() + "]";
  }

  PermissionAccess enrollmentAccess() {
    return access
        .access(COURSE_ENROLLMENT_IMPORT)
        .intersect(access.access(COURSE_ENROLLMENT_CREATE));
  }

  CourseOptions options(Course course) {
    var plan = course.getStudyPlan();
    var label =
        course.getAcademicYear().getYear()
            + " · "
            + shorten(plan.getTrainingPath().getName(), 45)
            + " · "
            + shorten(plan.getName(), 45)
            + " · "
            + shorten(course.getAcademicSpace().getName(), 60);
    if (course.getInstrument() != null) {
      label += " · " + shorten(course.getInstrument().getName(), 40);
    }
    label += " [" + course.getId() + "]";
    var classes = new LinkedHashMap<UUID, ClassOptions>();
    var current = options.execute(course.getInstitution().getId(), course.getId());
    for (var group : current.classes()) {
      var assignments = new LinkedHashMap<String, CourseScheduleAssignmentRequest>();
      var teachers =
          group.teachers().stream()
              .map(teacher -> teacher.fullName())
              .sorted()
              .collect(java.util.stream.Collectors.joining(", "));
      var teacherLabel = teachers.isEmpty() ? "" : " · " + shorten(teachers, 70);
      for (var day : group.days()) {
        for (var schedule : day.schedules()) {
          var prefix = dayLabel(day.dayOfWeek()) + " ";
          if ("INDIVIDUAL".equals(current.format())) {
            for (var slot : schedule.individualSlots()) {
              var choice =
                  prefix
                      + slot.startTime()
                      + "–"
                      + slot.endTime()
                      + teacherLabel
                      + " ["
                      + schedule.id()
                      + "/"
                      + slot.id()
                      + "]";
              assignments.put(
                  choice, new CourseScheduleAssignmentRequest(schedule.id(), slot.id()));
            }
          } else {
            var choice =
                prefix
                    + schedule.startTime()
                    + "–"
                    + schedule.endTime()
                    + " ["
                    + schedule.id()
                    + "]";
            assignments.put(choice, new CourseScheduleAssignmentRequest(schedule.id(), null));
          }
        }
      }
      classes.put(
          group.id(),
          new ClassOptions(
              group.label() + " [" + group.id() + "]", Collections.unmodifiableMap(assignments)));
    }
    return new CourseOptions(course, label, Collections.unmodifiableMap(classes));
  }

  private static String shorten(String text, int limit) {
    if (text.length() <= limit) {
      return text;
    }
    int end = limit - 1;
    if (Character.isHighSurrogate(text.charAt(end - 1))) {
      end--;
    }
    return text.substring(0, end) + "…";
  }

  private static String dayLabel(String day) {
    return switch (day) {
      case "MONDAY" -> "Lunes";
      case "TUESDAY" -> "Martes";
      case "WEDNESDAY" -> "Miércoles";
      case "THURSDAY" -> "Jueves";
      case "FRIDAY" -> "Viernes";
      case "SATURDAY" -> "Sábado";
      case "SUNDAY" -> "Domingo";
      default -> day;
    };
  }

  static @Nullable UUID labelId(String value) {
    int start = value.lastIndexOf('[');
    if (start < 0 || value.length() - start != 38 || !value.endsWith("]")) {
      return null;
    }
    try {
      return UUID.fromString(value.substring(start + 1, value.length() - 1));
    } catch (IllegalArgumentException exception) {
      return null;
    }
  }
}
