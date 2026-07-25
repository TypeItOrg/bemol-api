package ar.edu.utn.frvm.typeit.boero_api.institutional.exceptions;

import ar.edu.utn.frvm.typeit.boero_api.common.exceptions.ApplicationException;
import ar.edu.utn.frvm.typeit.boero_api.common.exceptions.ErrorCategory;

public class PersonAlreadyExistsException extends ApplicationException {
  public PersonAlreadyExistsException() {
    super(ErrorCategory.CONFLICT, InstitutionMessages.PERSON_ALREADY_EXISTS);
  }
}
