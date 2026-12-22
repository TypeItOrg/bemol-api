package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstitutionalAcademicReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivityDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivityReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetTeacherActivityDetailUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetTeacherActivityReportUseCase;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/institutions/{institutionId}/academic-reports")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class InstitutionalAcademicReportController {

  private final GetInstitutionalAcademicReportUseCase report;
  private final GetTeacherActivityReportUseCase teacherActivityReport;
  private final GetTeacherActivityDetailUseCase teacherActivityDetail;

  @GetMapping(version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public InstitutionalAcademicReportResponse get(
      @PathVariable final UUID institutionId, @RequestParam final UUID academicYearId) {
    return report.execute(institutionId, academicYearId);
  }

  @GetMapping(value = "/teachers", version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public TeacherActivityReportResponse getTeacherActivity(
      @PathVariable final UUID institutionId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId) {
    return teacherActivityReport.execute(institutionId, academicYearId, trainingPathId);
  }

  @GetMapping(value = "/teachers/{teacherId}", version = Version.V1)
  @RequiresPermission(PermissionCode.COURSE_ENROLLMENT_READ)
  public TeacherActivityDetailResponse getTeacherActivityDetail(
      @PathVariable final UUID institutionId,
      @PathVariable final UUID teacherId,
      @RequestParam final UUID academicYearId,
      @RequestParam(required = false) final @Nullable UUID trainingPathId) {
    return teacherActivityDetail.execute(institutionId, teacherId, academicYearId, trainingPathId);
  }
}
