package ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions;

import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ApplicationException;
import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ErrorCategory;

public class PrerequisiteExceptionForbiddenException extends ApplicationException {
  public PrerequisiteExceptionForbiddenException() {
    super(ErrorCategory.AUTHORIZATION, PrerequisiteExceptionMessages.EXCEPTION_PERMISSION_DENIED);
  }
}
