package ar.edu.utn.frvm.typeit.bemol_api.dataimport.exceptions;

import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ApplicationException;
import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ErrorCategory;

public final class DataImportException extends ApplicationException {
  private DataImportException(ErrorCategory category, String code, String message) {
    super(category, message, code);
  }

  public static DataImportException invalid(String code, String message) {
    return new DataImportException(ErrorCategory.INVALID_INPUT, code, message);
  }

  public static DataImportException conflict(String code, String message) {
    return new DataImportException(ErrorCategory.CONFLICT, code, message);
  }
}
