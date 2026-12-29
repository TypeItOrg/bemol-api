package ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ImportPreview(
    String type,
    int schemaVersion,
    boolean confirmable,
    @Nullable UUID validationId,
    @Nullable Instant expiresAt,
    Counts counts,
    Map<String, Integer> entityCounts,
    List<Issue> issues,
    List<Row> rows) {
  public record Row(int number, RowAction action, List<String> values) {}

  public enum RowAction {
    CREATE_PERSON_AND_STUDENT,
    CREATE_STUDENT,
    REUSE_STUDENT,
    CREATE_ENROLLMENT,
    REUSE_ENROLLMENT
  }

  public record Counts(int totalRows, int validRows, int reusableRows, int errorRows) {}

  public record Issue(String sheet, int row, String field, String code, String message) {}
}
