package ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AcademicReportSection {
  OVERVIEW(PermissionCode.REPORT_OVERVIEW_READ),
  INSTRUMENTS(PermissionCode.REPORT_INSTRUMENTS_READ),
  TEACHERS(PermissionCode.REPORT_TEACHERS_READ),
  APPROVALS(PermissionCode.REPORT_SPACE_RESULTS_READ);

  private final PermissionCode permission;
}
