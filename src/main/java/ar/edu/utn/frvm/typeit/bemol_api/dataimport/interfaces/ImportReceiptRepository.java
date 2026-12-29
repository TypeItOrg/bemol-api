package ar.edu.utn.frvm.typeit.bemol_api.dataimport.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.dataimport.entities.ImportReceipt;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface ImportReceiptRepository extends Repository<ImportReceipt, UUID> {
  Optional<ImportReceipt> findByValidationId(UUID validationId);

  ImportReceipt save(ImportReceipt receipt);
}
