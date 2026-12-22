package ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions;

import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ApplicationException;
import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ErrorCategory;
import java.io.Serial;

public class PrerequisiteExceptionForbiddenException extends ApplicationException {
  @Serial private static final long serialVersionUID = 1L;

  public PrerequisiteExceptionForbiddenException() {
    super(ErrorCategory.AUTHORIZATION, PrerequisiteExceptionMessages.EXCEPTION_PERMISSION_DENIED);
  }
}
