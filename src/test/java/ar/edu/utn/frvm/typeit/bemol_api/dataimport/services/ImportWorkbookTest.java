package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.edu.utn.frvm.typeit.bemol_api.dataimport.exceptions.DataImportException;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CourseScheduleAssignmentRequest;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ImportWorkbookTest {
  private final ImportWorkbook workbook = new ImportWorkbook();
  private final UUID institution = UUID.randomUUID();

  @Test
  void bindsTemplateToInstitutionAndRejectsFormulaWithOriginalCellLocation() throws Exception {
    var template =
        workbook.template(
            ImportType.PEOPLE_STUDENTS,
            institution,
            Instant.EPOCH,
            List.of("Argentina [ARG]"),
            List.of(),
            List.of());
    try (var book = new XSSFWorkbook(new ByteArrayInputStream(template));
        var output = new ByteArrayOutputStream()) {
      var sheet = book.getSheet("Personas");
      assertThat(
              sheet
                  .getDataValidations()
                  .getFirst()
                  .getRegions()
                  .getCellRangeAddresses()[0]
                  .getLastRow())
          .isEqualTo(2000);
      assertThat(sheet.getRow(2000).getCell(6).getCellStyle().getWrapText()).isTrue();
      var row = sheet.getRow(7);
      row.createCell(0).setCellValue("01234567");
      row.createCell(6).setCellFormula("1+2");
      book.write(output);
      var bytes = output.toByteArray();
      var input = workbook.read(ImportType.PEOPLE_STUDENTS, institution, bytes);
      assertThat(input.rows())
          .singleElement()
          .satisfies(value -> assertThat(value.value(0)).isEqualTo("01234567"));
      assertThat(input.issues())
          .singleElement()
          .satisfies(
              issue -> {
                assertThat(issue.row()).isEqualTo(8);
                assertThat(issue.field()).isEqualTo("Correo");
                assertThat(issue.code()).isEqualTo("INVALID_CELL");
              });
      assertThat(workbook.read(ImportType.PEOPLE_STUDENTS, UUID.randomUUID(), bytes).issues())
          .singleElement()
          .satisfies(issue -> assertThat(issue.code()).isEqualTo("TEMPLATE_MISMATCH"));
    }
  }

  @Test
  void generatesNamedDependentListsForAllRowsAndSevenAssignmentColumns() throws Exception {
    var id = UUID.randomUUID();
    var option =
        new ImportCatalog.ClassOptions(
            "Clase 1", Map.of("Lunes 10:00", new CourseScheduleAssignmentRequest(id, null)));
    var course = new ImportCatalog.CourseOptions(null, "Curso 1", Map.of(id, option));
    var bytes =
        workbook.template(
            ImportType.COURSE_ENROLLMENTS,
            institution,
            Instant.EPOCH,
            List.of(),
            List.of(course),
            List.of());
    try (var book = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
      var sheet = book.getSheet("Cursadas");
      assertThat(book.isSheetHidden(book.getSheetIndex("Catalogos"))).isTrue();
      assertThat(sheet.getDataValidations()).hasSize(5);
      assertThat(
              sheet
                  .getDataValidations()
                  .getFirst()
                  .getRegions()
                  .getCellRangeAddresses()[0]
                  .getFirstColumn())
          .isZero();
      assertThat(
              sheet
                  .getDataValidations()
                  .get(1)
                  .getRegions()
                  .getCellRangeAddresses()[0]
                  .getFirstColumn())
          .isEqualTo(10);
      assertThat(
              sheet
                  .getCTWorksheet()
                  .getDataValidations()
                  .getDataValidationArray(3)
                  .getShowDropDown())
          .isFalse();
      var group = sheet.getDataValidations().get(3);
      assertThat(group.getValidationConstraint().getFormula1())
          .contains("INDIRECT", "$B2", "MATCH");
      var assignment = sheet.getDataValidations().get(4);
      assertThat(assignment.getValidationConstraint().getFormula1())
          .contains("INDIRECT", "$B2", "$C2", "MATCH");
      var range = assignment.getRegions().getCellRangeAddresses()[0];
      assertThat(range.getLastRow()).isEqualTo(2000);
      assertThat(range.getFirstColumn()).isEqualTo(3);
      assertThat(range.getLastColumn()).isEqualTo(9);
    }
  }

  @Test
  void hidesReferencesAndResolvesIdenticalLabelsWithinTheirCourse() throws Exception {
    var student = UUID.randomUUID();
    var first = UUID.randomUUID();
    var second = UUID.randomUUID();
    var firstSlot = UUID.randomUUID();
    var secondSlot = UUID.randomUUID();
    var visibleTime = "Lunes 10:00–11:00";
    var className = "Clase 1";
    var firstClass =
        new ImportCatalog.ClassOptions(
            className + " [" + first + "]",
            Map.of(
                visibleTime + " [" + firstSlot + "]",
                new CourseScheduleAssignmentRequest(firstSlot, null)));
    var secondClass =
        new ImportCatalog.ClassOptions(
            className + " [" + second + "]",
            Map.of(
                visibleTime + " [" + secondSlot + "]",
                new CourseScheduleAssignmentRequest(secondSlot, null)));
    var firstCourse =
        new ImportCatalog.CourseOptions(
            null, "Lenguaje [" + first + "]", Map.of(first, firstClass));
    var secondCourse =
        new ImportCatalog.CourseOptions(
            null, "Lenguaje [" + second + "]", Map.of(second, secondClass));
    var bytes =
        workbook.template(
            ImportType.COURSE_ENROLLMENTS,
            institution,
            Instant.EPOCH,
            List.of(),
            List.of(firstCourse, secondCourse),
            List.of("Alumno [" + student + "]"));
    try (var book = new XSSFWorkbook(new ByteArrayInputStream(bytes));
        var output = new ByteArrayOutputStream()) {
      assertThat(book.isSheetVeryHidden(book.getSheetIndex("Metadatos"))).isTrue();
      for (var row : book.getSheet("Catalogos")) {
        assertThat(row.getCell(0).getStringCellValue())
            .doesNotContain(
                first.toString(),
                second.toString(),
                firstSlot.toString(),
                secondSlot.toString(),
                student.toString());
      }
      var row = book.getSheet("Cursadas").getRow(2000);
      row.getCell(0).setCellValue("Alumno");
      row.getCell(1).setCellValue("Lenguaje (2)");
      row.getCell(2).setCellValue(className);
      row.getCell(3).setCellValue(visibleTime);
      assertThat(row.getCell(1).getCellStyle().getWrapText()).isTrue();
      book.write(output);
      var input = workbook.read(ImportType.COURSE_ENROLLMENTS, institution, output.toByteArray());
      assertThat(input.issues()).isEmpty();
      assertThat(input.rows())
          .singleElement()
          .satisfies(
              value -> {
                assertThat(value.value(0)).isEqualTo("Alumno [" + student + "]");
                assertThat(value.value(1)).isEqualTo(secondCourse.label());
                assertThat(value.value(2)).isEqualTo(secondClass.label());
                assertThat(value.value(3)).endsWith("[" + secondSlot + "]");
              });
    }
  }

  @Test
  void rejectsUnrecognizedPackages() {
    assertThatThrownBy(
            () ->
                workbook.read(
                    ImportType.PEOPLE_STUDENTS, institution, new byte[] {'P', 'K', 3, 4, 0, 0}))
        .isInstanceOf(DataImportException.class);
  }
}
