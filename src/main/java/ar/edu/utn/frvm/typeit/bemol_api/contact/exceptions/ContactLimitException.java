package ar.edu.utn.frvm.typeit.bemol_api.contact.exceptions;

import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ApplicationException;
import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ErrorCategory;
import java.io.Serial;

public class ContactLimitException extends ApplicationException {

  @Serial private static final long serialVersionUID = 1L;

  public ContactLimitException() {
    super(ErrorCategory.RATE_LIMIT, ContactMessages.LIMIT_REACHED);
  }
}
