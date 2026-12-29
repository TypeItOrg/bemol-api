package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollmentGrade;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CreateCourseEnrollmentGradeRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

final class ImportGradeColumns {
  private ImportGradeColumns() {}

  static List<CreateCourseEnrollmentGradeRequest> read(
      ImportWorkbook.InputRow row, ImportBatch batch) {
    var grades = new ArrayList<CreateCourseEnrollmentGradeRequest>();
    var titles = new HashSet<String>();
    for (int index = 0; index < ImportType.MAX_GRADES; index++) {
      int column = ImportType.FIRST_EVALUATION_COLUMN + index * 2;
      var title = row.value(column);
      var value = row.value(column + 1);
      if (title.isEmpty() && value.isEmpty()) {
        continue;
      }
      if (title.isEmpty()) {
        title = "Evaluación " + (index + 1);
      }
      try {
        title = CourseEnrollmentGrade.normalizeEvaluation(title);
      } catch (EnrollmentValidationException exception) {
        batch.issue(row.number(), column, "INVALID_EVALUATION", exception.getMessage());
        continue;
      }
      if (!titles.add(key(title))) {
        batch.issue(
            row.number(),
            column,
            "DUPLICATE_EVALUATION",
            "La evaluación está repetida en esta cursada.");
        continue;
      }
      try {
        if (!value.matches("[0-9]+(?:[.,][0-9]+)?")) {
          throw new NumberFormatException();
        }
        var grade = CourseEnrollmentGrade.normalizeValue(new BigDecimal(value.replace(',', '.')));
        grades.add(new CreateCourseEnrollmentGradeRequest(title, grade));
      } catch (NumberFormatException exception) {
        batch.issue(
            row.number(), column + 1, "INVALID_GRADE", "Ingresá una nota numérica de 1 a 10.");
      } catch (EnrollmentValidationException exception) {
        batch.issue(row.number(), column + 1, "INVALID_GRADE", exception.getMessage());
      }
    }
    return List.copyOf(grades);
  }

  static String key(String title) {
    return title.strip().toLowerCase(Locale.ROOT);
  }
}
