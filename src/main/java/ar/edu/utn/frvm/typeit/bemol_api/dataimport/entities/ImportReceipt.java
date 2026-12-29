package ar.edu.utn.frvm.typeit.bemol_api.dataimport.entities;

import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportResult;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "data_import_receipts")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ImportReceipt {
  @Id private UUID validationId;
  private UUID institutionId;
  private UUID actorId;
  private UUID activePersonId;
  private String importType;
  private int schemaVersion;
  private String fileHash;
  private Instant confirmedAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Integer> entityCounts;

  public ImportReceipt(
      UUID id,
      UUID institution,
      UUID actor,
      UUID active,
      ImportType type,
      String hash,
      Instant confirmedAt,
      Map<String, Integer> entityCounts) {
    this.validationId = id;
    this.institutionId = institution;
    this.actorId = actor;
    this.activePersonId = active;
    this.importType = type.getPath();
    this.schemaVersion = ImportType.VERSION;
    this.fileHash = hash;
    this.confirmedAt = confirmedAt;
    this.entityCounts = Map.copyOf(entityCounts);
  }

  public boolean matches(UUID institution, UUID actor, UUID active, ImportType type, String hash) {
    return institutionId.equals(institution)
        && actorId.equals(actor)
        && activePersonId.equals(active)
        && importType.equals(type.getPath())
        && fileHash.equals(hash);
  }

  public ImportResult result() {
    return new ImportResult(
        validationId, importType, confirmedAt, actorId, "SUCCEEDED", entityCounts);
  }
}
