package ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions;

import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ApplicationException;
import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ErrorCategory;
import java.io.Serial;

public final class DemographicReportException extends ApplicationException {
  @Serial private static final long serialVersionUID = 1L;

  public DemographicReportException(final String message) {
    super(ErrorCategory.INVALID_INPUT, message);
  }
}
