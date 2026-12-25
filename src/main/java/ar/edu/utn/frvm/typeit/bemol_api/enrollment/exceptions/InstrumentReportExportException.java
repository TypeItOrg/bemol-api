package ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions;

import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ApplicationException;
import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ErrorCategory;
import java.io.Serial;

public final class InstrumentReportExportException extends ApplicationException {
  @Serial private static final long serialVersionUID = 1L;

  public InstrumentReportExportException(final String message) {
    super(ErrorCategory.INVALID_INPUT, message);
  }
}
