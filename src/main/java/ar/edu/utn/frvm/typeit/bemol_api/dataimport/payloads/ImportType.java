package ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.exceptions.DataImportException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ImportType {
  PEOPLE_STUDENTS(
      "people-students",
      "Personas",
      PermissionCode.PEOPLE_STUDENT_IMPORT,
      List.of(
          "DNI", "Nombre", "Apellido", "Fecha_nacimiento", "Telefono", "Nacionalidad", "Correo")),
  COURSE_ENROLLMENTS(
      "course-enrollments",
      "Cursadas",
      PermissionCode.COURSE_ENROLLMENT_IMPORT,
      enrollmentHeaders());

  public static final int VERSION = 3;
  public static final int STATUS_COLUMN = 10;
  public static final int FIRST_EVALUATION_COLUMN = STATUS_COLUMN + 1;
  public static final int MAX_GRADES = 10;
  public static final int MAX_ROWS = 2_000;
  public static final int MAX_BYTES = 5 * 1024 * 1024;
  private final String path;
  private final String sheet;
  private final PermissionCode permission;
  private final List<String> headers;

  private static List<String> enrollmentHeaders() {
    var headers = new ArrayList<>(List.of("Estudiante", "Curso", "Clase"));
    IntStream.rangeClosed(1, 7).forEach(index -> headers.add("Asignacion_" + index));
    headers.add("Estado");
    for (int index = 1; index <= MAX_GRADES; index++) {
      headers.add("Evaluacion_" + index);
      headers.add("Nota_" + index);
    }
    return List.copyOf(headers);
  }

  public List<String> headersForVersion(String version) {
    if (this != COURSE_ENROLLMENTS || Integer.toString(VERSION).equals(version)) {
      return headers;
    }
    var legacy = new ArrayList<>(headers.subList(0, STATUS_COLUMN));
    legacy.set(0, "DNI");
    return legacy;
  }

  public static ImportType parse(String value) {
    return Stream.of(values())
        .filter(type -> type.path.equals(value))
        .findFirst()
        .orElseThrow(
            () -> DataImportException.invalid("INVALID_TYPE", "Tipo de importación inválido."));
  }
}
