package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview.Counts;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview.Issue;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview.Row;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview.RowAction;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

final class ImportBatch {
  final ImportType type;
  final List<Issue> issues;
  final List<Row> rows = new ArrayList<>();
  final List<Consumer<Institution>> changes = new ArrayList<>();
  final List<String> revision = new ArrayList<>();
  final Set<UUID> coursesToUpdate = new java.util.TreeSet<>();
  final Map<String, Integer> entities = new HashMap<>();
  private final Set<Integer> rejected = new HashSet<>();
  private final int total;
  private int reusable;

  ImportBatch(ImportType type, ImportWorkbook.Input input) {
    this.type = type;
    total = input.rows().size();
    issues = new ArrayList<>(input.issues());
    issues.forEach(issue -> rejected.add(issue.row()));
    var keys =
        type == ImportType.PEOPLE_STUDENTS
            ? List.of("peopleCreated", "peopleReused", "studentsCreated", "studentsReused")
            : List.of(
                "enrollmentsCreated", "enrollmentsReused", "assignmentsCreated", "gradesCreated");
    keys.forEach(key -> entities.put(key, 0));
  }

  static String duplicateRows(List<Integer> rows) {
    var first = rows.subList(0, Math.min(8, rows.size()));
    return rows.size() == first.size()
        ? first.toString()
        : first + " y " + (rows.size() - first.size()) + " más";
  }

  void issue(int row, int column, String code, String message) {
    rejected.add(row);
    issues.add(new Issue(type.getSheet(), row, type.getHeaders().get(column), code, message));
  }

  boolean rejected(int row) {
    return rejected.contains(row);
  }

  void count(String key, int amount) {
    entities.merge(key, amount, Integer::sum);
  }

  void accept(ImportWorkbook.InputRow input, RowAction action, String state) {
    rows.add(new Row(input.number(), action, input.displayCells()));
    if (action == RowAction.REUSE_STUDENT || action == RowAction.REUSE_ENROLLMENT) {
      reusable++;
    }
    revision.add(state);
  }

  Counts counts() {
    int errors = total == 0 ? 0 : rejected.size();
    return new Counts(total, total - reusable - errors, reusable, errors);
  }
}
