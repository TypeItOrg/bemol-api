package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import static ar.edu.utn.frvm.typeit.bemol_api.common.validation.PersonFieldConstraints.DOCUMENT_PATTERN;

import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.PersonAccessInvitationRepository;
import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.UserRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.SystemRoleCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AssignPersonSystemRoleUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.InitialRoleAssignmentGuard;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview.RowAction;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.services.ImportWorkbook.InputRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.CourseEnrollmentContext;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Country;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.StudentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.PersonRepository;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.StudentRepository;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.services.CreatePersonUseCase;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ImportPeople {
  private final PersonRepository people;
  private final StudentRepository students;
  private final UserRepository users;
  private final PersonAccessInvitationRepository invitations;
  private final CreatePersonUseCase registration;
  private final CourseEnrollmentContext studentEnrollment;
  private final AssignPersonSystemRoleUseCase roles;
  private final InitialRoleAssignmentGuard delegation;
  private final ImportCatalog catalog;
  private final Validator validator;
  private final Clock clock;

  record Registry(Map<String, Person> people, Map<UUID, Student> students) {}

  Registry registry(UUID institution, List<InputRow> rows) {
    var documents =
        rows.stream()
            .map(row -> row.value(0))
            .filter(value -> value.matches(DOCUMENT_PATTERN))
            .distinct()
            .toList();
    if (documents.isEmpty()) {
      return new Registry(Map.of(), Map.of());
    }
    var byDocument =
        people
            .findByDocumentNumberInAndInstitution_IdInAndDeletedFalse(
                documents, List.of(institution))
            .stream()
            .collect(Collectors.toMap(Person::getDocumentNumber, Function.identity()));
    var ids = byDocument.values().stream().map(Person::getId).toList();
    var byPerson =
        ids.isEmpty()
            ? Map.<UUID, Student>of()
            : students.findByInstitution_IdAndPerson_IdIn(institution, ids).stream()
                .collect(
                    Collectors.toMap(student -> student.getPerson().getId(), Function.identity()));
    return new Registry(byDocument, byPerson);
  }

  void plan(UUID institution, List<InputRow> rows, ImportBatch batch) {
    var registry = registry(institution, rows);
    var countries = catalog.countries();
    var duplicates = rows.stream().collect(Collectors.groupingBy(row -> row.value(0)));
    var candidates =
        registry.people().values().stream()
            .map(Person::getId)
            .filter(id -> !registry.students().containsKey(id))
            .toList();
    var existingAccess = new HashSet<UUID>();
    if (!candidates.isEmpty()) {
      users
          .findByPerson_IdInAndInstitution_Id(candidates, institution)
          .forEach(user -> existingAccess.add(user.getPerson().getId()));
      invitations
          .findPendingByPersonIds(candidates, institution, clock.instant())
          .forEach(invitation -> existingAccess.add(invitation.getPerson().getId()));
    }
    for (var row : rows) {
      String document = row.value(0);
      if (!document.matches(DOCUMENT_PATTERN)) {
        batch.issue(row.number(), 0, "INVALID_DNI", "El DNI debe tener ocho dígitos.");
      } else if (duplicates.get(document).size() > 1) {
        var numbers = duplicates.get(document).stream().map(InputRow::number).toList();
        batch.issue(
            row.number(),
            0,
            "DUPLICATE_DNI",
            "DNI repetido en las filas " + ImportBatch.duplicateRows(numbers) + ".");
      }
      if (batch.rejected(row.number())) {
        continue;
      }
      var person = registry.people().get(document);
      var student = person == null ? null : registry.students().get(person.getId());
      var draft = personFields(row, batch, person == null, countries);
      if (person != null) {
        compare(row, batch, person, draft);
      }
      if (student != null && student.getStatus() != StudentStatus.ACTIVE) {
        batch.issue(row.number(), 0, "INACTIVE_STUDENT", "El vínculo de estudiante está inactivo.");
      }
      if (batch.rejected(row.number())) {
        continue;
      }
      boolean assignRole =
          student == null && (person == null || !existingAccess.contains(person.getId()));
      if (assignRole) {
        delegation.checkDelegation(
            SecurityContextHolder.getContext().getAuthentication(),
            institution,
            SystemRoleCode.STUDENT);
      }
      batch.count(person == null ? "peopleCreated" : "peopleReused", 1);
      batch.count(student == null ? "studentsCreated" : "studentsReused", 1);
      var action = RowAction.CREATE_STUDENT;
      if (student != null) {
        action = RowAction.REUSE_STUDENT;
      } else if (person == null) {
        action = RowAction.CREATE_PERSON_AND_STUDENT;
      }
      batch.accept(row, action, row.number() + ":" + identity(person, student) + ":" + assignRole);

      if (student == null) {
        batch.changes.add(
            tenant -> {
              Person target = person;
              if (target == null) {
                target =
                    registration.registerWithoutAccount(
                        draft.toBuilder().institution(tenant).build());
              }
              studentEnrollment.getOrCreateStudent(tenant, target);
              if (assignRole) {
                roles.executePreservingRoles(target, SystemRoleCode.STUDENT);
              }
            });
      }
    }
  }

  private Person personFields(
      InputRow row, ImportBatch batch, boolean required, Map<String, Country> countries) {
    var birthDate = parseBirthDate(row, batch, required);
    var country = countries.get(row.value(5));
    if (country == null && (required || !row.value(5).isEmpty())) {
      batch.issue(
          row.number(), 5, "INVALID_COUNTRY", "Elegí una nacionalidad de la lista vigente.");
    }
    validate(row, batch, 1, "firstName", row.value(1), required);
    validate(row, batch, 2, "lastName", row.value(2), required);
    validate(row, batch, 4, "phoneNumber", row.value(4), required);
    validate(row, batch, 6, "email", row.value(6), false);
    return Person.builder()
        .documentNumber(row.value(0))
        .firstName(row.value(1))
        .lastName(row.value(2))
        .birthDate(birthDate)
        .phoneNumber(row.value(4))
        .nationalityCountry(country)
        .email(row.value(6).isEmpty() ? null : row.value(6))
        .build();
  }

  private @Nullable LocalDate parseBirthDate(InputRow row, ImportBatch batch, boolean required) {
    var value = row.value(3);
    if (value.isEmpty() && !required) {
      return null;
    }
    try {
      if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
        throw new DateTimeParseException("Invalid ISO date", value, 0);
      }
      var date = LocalDate.parse(value);
      validate(row, batch, 3, "birthDate", date, true);
      return date;
    } catch (DateTimeParseException exception) {
      batch.issue(
          row.number(),
          3,
          "INVALID_DATE",
          "Informá una fecha de nacimiento válida en formato AAAA-MM-DD.");
      return null;
    }
  }

  private void validate(
      InputRow row,
      ImportBatch batch,
      int column,
      String property,
      Object value,
      boolean required) {
    if (!required && "".equals(value)) {
      return;
    }
    validator
        .validateValue(Person.class, property, value)
        .forEach(
            violation ->
                batch.issue(row.number(), column, "INVALID_FIELD", violation.getMessage()));
  }

  private void compare(InputRow row, ImportBatch batch, Person existing, Person draft) {
    compareField(row, batch, 1, existing.getFirstName().strip().equals(draft.getFirstName()));
    compareField(row, batch, 2, existing.getLastName().strip().equals(draft.getLastName()));
    compareField(
        row, batch, 3, java.util.Objects.equals(existing.getBirthDate(), draft.getBirthDate()));
    compareField(row, batch, 4, existing.getPhoneNumber().strip().equals(draft.getPhoneNumber()));
    compareField(
        row,
        batch,
        5,
        draft.getNationalityCountry() != null
            && existing
                .getNationalityCountry()
                .getId()
                .equals(draft.getNationalityCountry().getId()));
    compareField(
        row,
        batch,
        6,
        existing.getEmail() != null
            && existing.getEmail().strip().equalsIgnoreCase(draft.getEmail()));
  }

  private void compareField(InputRow row, ImportBatch batch, int column, boolean same) {
    if (!row.value(column).isEmpty() && !same) {
      batch.issue(
          row.number(),
          column,
          "PERSON_CONFLICT",
          "El dato informado difiere del registro existente.");
    }
  }

  private String identity(@Nullable Person person, @Nullable Student student) {
    String personState = person == null ? "new" : person.getId() + ":" + person.getUpdatedAt();
    return student == null
        ? personState + ":new"
        : personState + ":" + student.getId() + ":" + student.getUpdatedAt();
  }
}
