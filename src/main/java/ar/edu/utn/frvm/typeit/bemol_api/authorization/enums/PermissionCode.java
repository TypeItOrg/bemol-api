package ar.edu.utn.frvm.typeit.bemol_api.authorization.enums;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.exceptions.AuthorizationMessages;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PermissionCode {
  INSTITUTION_PERSON_READ_ANY(
      "institution:person:read-any", PermissionGroup.PEOPLE, "Ver usuarios"),
  INSTITUTION_PERSON_CREATE("institution:person:create", PermissionGroup.PEOPLE, "Crear usuarios"),
  INSTITUTION_PERSON_UPDATE_ANY(
      "institution:person:update-any", PermissionGroup.PEOPLE, "Editar usuarios"),
  INSTITUTION_PERSON_DELETE(
      "institution:person:delete", PermissionGroup.PEOPLE, "Eliminar usuarios"),
  INSTITUTION_USER_STATUS_UPDATE(
      "institution:users:update-status", PermissionGroup.PEOPLE, "Activar o desactivar usuarios"),
  INSTITUTION_ROLE_ASSIGN("institution:roles:assign", PermissionGroup.ROLES, "Asignar roles"),
  INSTITUTION_ROLE_REVOKE("institution:roles:revoke", PermissionGroup.ROLES, "Revocar roles"),
  INSTITUTION_ROLE_READ("institution:roles:read", PermissionGroup.ROLES, "Ver roles"),
  INSTITUTION_ROLE_CREATE("institution:roles:create", PermissionGroup.ROLES, "Crear roles"),
  INSTITUTION_ROLE_UPDATE("institution:roles:update", PermissionGroup.ROLES, "Actualizar roles"),
  INSTITUTION_ROLE_DELETE("institution:roles:delete", PermissionGroup.ROLES, "Eliminar roles"),
  COURSE_ENROLLMENT_GRADE_READ(
      "institution:course-enrollment-grade:read",
      PermissionGroup.GRADES,
      "Consultar notas de estudiantes"),
  COURSE_ENROLLMENT_GRADE_CREATE(
      "institution:course-enrollment-grade:create",
      PermissionGroup.GRADES,
      "Añadir notas de estudiantes"),
  COURSE_ENROLLMENT_GRADE_UPDATE(
      "institution:course-enrollment-grade:update",
      PermissionGroup.GRADES,
      "Modificar notas de estudiantes"),
  COURSE_ENROLLMENT_GRADE_DELETE(
      "institution:course-enrollment-grade:delete",
      PermissionGroup.GRADES,
      "Eliminar notas de estudiantes"),
  COURSE_ENROLLMENT_GRADE_PUBLISH(
      "institution:course-enrollment-grade:publish",
      PermissionGroup.GRADES,
      "Publicar notas de estudiantes"),
  INSTITUTION_READ(
      "institution:read", PermissionGroup.INSTITUTION, "Ver detalles de la institución"),
  INSTITUTION_UPDATE(
      "institution:update", PermissionGroup.INSTITUTION, "Editar detalles de la institución"),
  ACADEMIC_YEAR_READ(
      "institution:academic-year:read", PermissionGroup.ACADEMIC, "Ver ciclos lectivos"),
  ACADEMIC_YEAR_CREATE(
      "institution:academic-year:create", PermissionGroup.ACADEMIC, "Crear ciclos lectivos"),
  ACADEMIC_YEAR_UPDATE(
      "institution:academic-year:update", PermissionGroup.ACADEMIC, "Editar ciclos lectivos"),
  ACADEMIC_YEAR_STATUS_UPDATE(
      "institution:academic-year:update-status",
      PermissionGroup.ACADEMIC,
      "Cambiar estado de ciclos lectivos"),
  ACADEMIC_YEAR_DELETE(
      "institution:academic-year:delete", PermissionGroup.ACADEMIC, "Eliminar ciclos lectivos"),
  ACADEMIC_YEAR_RESTORE(
      "institution:academic-year:restore", PermissionGroup.ACADEMIC, "Restaurar ciclos lectivos"),
  DOCUMENT_CATALOG_READ(
      "institution:document-catalog:read", PermissionGroup.ACADEMIC, "Ver catálogo documental"),
  DOCUMENT_CATALOG_MANAGE(
      "institution:document-catalog:manage",
      PermissionGroup.ACADEMIC,
      "Administrar catálogo documental"),
  TRAINING_PATH_READ(
      "institution:training-path:read", PermissionGroup.ACADEMIC, "Ver trayectos formativos"),
  TRAINING_PATH_CREATE(
      "institution:training-path:create", PermissionGroup.ACADEMIC, "Crear trayectos formativos"),
  TRAINING_PATH_UPDATE(
      "institution:training-path:update", PermissionGroup.ACADEMIC, "Editar trayectos formativos"),
  TRAINING_PATH_STATUS_UPDATE(
      "institution:training-path:update-status",
      PermissionGroup.ACADEMIC,
      "Activar o desactivar trayectos formativos"),
  TRAINING_PATH_DELETE(
      "institution:training-path:delete",
      PermissionGroup.ACADEMIC,
      "Eliminar trayectos formativos"),
  TRAINING_PATH_RESTORE(
      "institution:training-path:restore",
      PermissionGroup.ACADEMIC,
      "Restaurar trayectos formativos"),
  STUDY_PLAN_READ("institution:study-plan:read", PermissionGroup.ACADEMIC, "Ver planes de estudio"),
  STUDY_PLAN_CREATE(
      "institution:study-plan:create", PermissionGroup.ACADEMIC, "Crear planes de estudio"),
  STUDY_PLAN_UPDATE(
      "institution:study-plan:update", PermissionGroup.ACADEMIC, "Editar planes de estudio"),
  STUDY_PLAN_STATUS_UPDATE(
      "institution:study-plan:update-status",
      PermissionGroup.ACADEMIC,
      "Activar o desactivar planes de estudio"),
  STUDY_PLAN_CURRICULUM_UPDATE(
      "institution:study-plan:curriculum-update",
      PermissionGroup.ACADEMIC,
      "Editar estructura curricular"),
  STUDY_PLAN_DELETE(
      "institution:study-plan:delete", PermissionGroup.ACADEMIC, "Eliminar planes de estudio"),
  STUDY_PLAN_RESTORE(
      "institution:study-plan:restore", PermissionGroup.ACADEMIC, "Restaurar planes de estudio"),
  ACADEMIC_OFFER_READ(
      "institution:academic-offer:read",
      PermissionGroup.ACADEMIC,
      "Consultar oferta académica disponible"),
  ACADEMIC_SPACE_READ(
      "institution:academic-space:read", PermissionGroup.ACADEMIC, "Ver espacios académicos"),
  ACADEMIC_SPACE_CREATE(
      "institution:academic-space:create", PermissionGroup.ACADEMIC, "Crear espacios académicos"),
  ACADEMIC_SPACE_UPDATE(
      "institution:academic-space:update", PermissionGroup.ACADEMIC, "Editar espacios académicos"),
  ACADEMIC_SPACE_STATUS_UPDATE(
      "institution:academic-space:update-status",
      PermissionGroup.ACADEMIC,
      "Activar o desactivar espacios académicos"),
  ACADEMIC_SPACE_DELETE(
      "institution:academic-space:delete",
      PermissionGroup.ACADEMIC,
      "Eliminar espacios académicos"),
  ACADEMIC_SPACE_RESTORE(
      "institution:academic-space:restore",
      PermissionGroup.ACADEMIC,
      "Restaurar espacios académicos"),
  INSTRUMENT_READ("institution:instrument:read", PermissionGroup.ACADEMIC, "Ver instrumentos"),
  INSTRUMENT_CREATE(
      "institution:instrument:create", PermissionGroup.ACADEMIC, "Crear instrumentos"),
  INSTRUMENT_UPDATE(
      "institution:instrument:update", PermissionGroup.ACADEMIC, "Editar instrumentos"),
  INSTRUMENT_STATUS_UPDATE(
      "institution:instrument:update-status",
      PermissionGroup.ACADEMIC,
      "Activar o desactivar instrumentos"),
  INSTRUMENT_DELETE(
      "institution:instrument:delete", PermissionGroup.ACADEMIC, "Eliminar instrumentos"),
  INSTRUMENT_RESTORE(
      "institution:instrument:restore", PermissionGroup.ACADEMIC, "Restaurar instrumentos"),
  ENROLLMENT_PERIOD_READ(
      "institution:enrollment-period:read",
      PermissionGroup.ACADEMIC,
      "Ver períodos de inscripción"),
  ENROLLMENT_PERIOD_CREATE(
      "institution:enrollment-period:create",
      PermissionGroup.ACADEMIC,
      "Crear períodos de inscripción"),
  ENROLLMENT_PERIOD_UPDATE(
      "institution:enrollment-period:update",
      PermissionGroup.ACADEMIC,
      "Editar períodos de inscripción"),
  ENROLLMENT_PERIOD_STATUS_UPDATE(
      "institution:enrollment-period:update-status",
      PermissionGroup.ACADEMIC,
      "Cambiar estado de períodos de inscripción"),
  ENROLLMENT_PERIOD_DELETE(
      "institution:enrollment-period:delete",
      PermissionGroup.ACADEMIC,
      "Eliminar períodos de inscripción"),
  SHIFT_READ("institution:shift:read", PermissionGroup.ACADEMIC, "Ver turnos"),
  SHIFT_CREATE("institution:shift:create", PermissionGroup.ACADEMIC, "Crear turnos"),
  SHIFT_UPDATE("institution:shift:update", PermissionGroup.ACADEMIC, "Editar turnos"),
  SHIFT_STATUS_UPDATE(
      "institution:shift:update-status", PermissionGroup.ACADEMIC, "Activar o desactivar turnos"),
  SHIFT_DELETE("institution:shift:delete", PermissionGroup.ACADEMIC, "Eliminar turnos"),
  SHIFT_RESTORE("institution:shift:restore", PermissionGroup.ACADEMIC, "Restaurar turnos"),
  COURSE_READ("institution:course:read", PermissionGroup.ACADEMIC, "Ver cursos"),
  COURSE_CREATE("institution:course:create", PermissionGroup.ACADEMIC, "Crear cursos"),
  COURSE_UPDATE("institution:course:update", PermissionGroup.ACADEMIC, "Editar cursos"),
  COURSE_STATUS_UPDATE(
      "institution:course:update-status", PermissionGroup.ACADEMIC, "Activar o desactivar cursos"),
  COURSE_DELETE("institution:course:delete", PermissionGroup.ACADEMIC, "Eliminar cursos"),
  COURSE_RESTORE("institution:course:restore", PermissionGroup.ACADEMIC, "Restaurar cursos"),
  ENROLLMENT_APPLICATION_READ(
      "institution:enrollment-application:read",
      PermissionGroup.ENROLLMENT,
      "Ver solicitudes de inscripción"),
  ENROLLMENT_DOCUMENT_REQUEST_CREATE(
      "institution:enrollment-document-request:create",
      PermissionGroup.ENROLLMENT,
      "Solicitar documentación adicional"),
  ENROLLMENT_ATTACHMENT_READ(
      "institution:enrollment-attachment:read",
      PermissionGroup.ENROLLMENT,
      "Consultar documentación de inscripción"),
  ENROLLMENT_ATTACHMENT_UPLOAD(
      "institution:enrollment-attachment:upload",
      PermissionGroup.ENROLLMENT,
      "Cargar documentación de inscripción"),
  ENROLLMENT_ATTACHMENT_REVIEW(
      "institution:enrollment-attachment:review",
      PermissionGroup.ENROLLMENT,
      "Revisar documentación de inscripción"),
  ENROLLMENT_ATTACHMENT_DELETE(
      "institution:enrollment-attachment:delete",
      PermissionGroup.ENROLLMENT,
      "Eliminar documentación de inscripción"),
  ENROLLMENT_APPLICATION_APPROVE(
      "institution:enrollment-application:approve",
      PermissionGroup.ENROLLMENT,
      "Aprobar solicitudes de inscripción"),
  ENROLLMENT_APPLICATION_REJECT(
      "institution:enrollment-application:reject",
      PermissionGroup.ENROLLMENT,
      "Rechazar solicitudes de inscripción"),
  OWN_ENROLLMENT_APPLICATION_READ(
      "institution:own-enrollment-application:read",
      PermissionGroup.SELF_SERVICE,
      "Consultar mis solicitudes de inscripción"),
  OWN_ENROLLMENT_APPLICATION_MANAGE(
      "institution:own-enrollment-application:manage",
      PermissionGroup.SELF_SERVICE,
      "Crear, modificar y enviar mis solicitudes de inscripción"),
  OWN_FORMATION_READ(
      "institution:own-formation:read",
      PermissionGroup.SELF_SERVICE,
      "Consultar mis materias y horarios"),
  TEACHING_READ(
      "institution:teaching:read",
      PermissionGroup.TEACHING,
      "Consultar mis clases, horarios y estudiantes"),
  TEACHING_ACADEMIC_STATUS_UPDATE(
      "institution:teaching:academic-status-update",
      PermissionGroup.TEACHING,
      "Modificar resultados académicos de mis clases"),
  TEACHING_GRADE_MANAGE(
      "institution:teaching:grade-manage",
      PermissionGroup.TEACHING,
      "Gestionar y publicar notas de mis clases"),
  GUARDIAN_LINK_REQUEST(
      "institution:guardian-link:request",
      PermissionGroup.ENROLLMENT,
      "Solicitar personas a cargo"),
  GUARDIAN_LINK_REVIEW(
      "institution:guardian-link:review",
      PermissionGroup.ENROLLMENT,
      "Validar representación de personas"),
  INSTITUTION_AUDIT_READ(
      "institution:audit:read", PermissionGroup.ACTIVITY, "Ver registro de auditoría"),
  INSTITUTION_EMAIL_READ(
      "institution:email:read", PermissionGroup.ACTIVITY, "Ver registro de correos"),
  REPORT_OVERVIEW_READ(
      "institution:report-overview:read",
      PermissionGroup.REPORTS,
      "Consultar indicadores generales de reportes"),
  REPORT_INSTRUMENTS_READ(
      "institution:report-instruments:read",
      PermissionGroup.REPORTS,
      "Consultar y exportar reportes por instrumento"),
  REPORT_TEACHERS_READ(
      "institution:report-teachers:read",
      PermissionGroup.REPORTS,
      "Consultar y exportar reportes por docente"),
  REPORT_SPACE_RESULTS_READ(
      "institution:report-space-results:read",
      PermissionGroup.REPORTS,
      "Consultar y exportar resultados por espacio curricular"),
  REPORT_STUDENT_HISTORY_READ(
      "institution:report-student-history:read",
      PermissionGroup.REPORTS,
      "Consultar y exportar trayectorias académicas"),
  REPORT_APPLICATIONS_READ(
      "institution:report-applications:read",
      PermissionGroup.REPORTS,
      "Consultar y exportar reportes de inscripciones"),
  REPORT_DEMOGRAPHICS_READ(
      "institution:report-demographics:read",
      PermissionGroup.REPORTS,
      "Consultar y exportar reportes demográficos"),
  COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE(
      "institution:course-enrollment:override-prerequisites",
      PermissionGroup.ENROLLMENT,
      "Autorizar excepciones de correlatividades"),
  COURSE_ENROLLMENT_READ(
      "institution:course-enrollment:read",
      PermissionGroup.ENROLLMENT,
      "Ver cursadas institucionales"),
  COURSE_ENROLLMENT_CREATE(
      "institution:course-enrollment:create",
      PermissionGroup.ENROLLMENT,
      "Crear cursadas manuales"),
  COURSE_ENROLLMENT_WITHDRAW(
      "institution:course-enrollment:withdraw",
      PermissionGroup.ENROLLMENT,
      "Registrar bajas de cursadas"),
  COURSE_ENROLLMENT_ACADEMIC_STATUS_UPDATE(
      "institution:course-enrollment:academic-status-update",
      PermissionGroup.ENROLLMENT,
      "Modificar resultados académicos"),
  ENROLLMENT_APPLICATION_COURSE_READ(
      "institution:enrollment-application-course:read",
      PermissionGroup.ENROLLMENT,
      "Ver solicitudes de cursada"),
  ENROLLMENT_APPLICATION_COURSE_ENROLL(
      "institution:enrollment-application-course:enroll",
      PermissionGroup.ENROLLMENT,
      "Inscribir solicitudes de cursada"),
  ENROLLMENT_APPLICATION_COURSE_REJECT(
      "institution:enrollment-application-course:reject",
      PermissionGroup.ENROLLMENT,
      "Rechazar solicitudes de cursada"),
  COURSE_WAITLIST_READ(
      "institution:course-waitlist:read", PermissionGroup.ENROLLMENT, "Ver listas de espera");

  private final String code;
  private final PermissionScope scope;
  private final PermissionGroup group;
  private final String description;

  PermissionCode(final String code, final PermissionGroup group, final String description) {
    this(code, PermissionScope.INSTITUTION, group, description);
  }

  public boolean supportsTrainingPaths() {
    return switch (this) {
      case TRAINING_PATH_READ,
          TRAINING_PATH_UPDATE,
          TRAINING_PATH_STATUS_UPDATE,
          TRAINING_PATH_DELETE,
          TRAINING_PATH_RESTORE,
          STUDY_PLAN_READ,
          STUDY_PLAN_CREATE,
          STUDY_PLAN_UPDATE,
          STUDY_PLAN_STATUS_UPDATE,
          STUDY_PLAN_CURRICULUM_UPDATE,
          STUDY_PLAN_DELETE,
          STUDY_PLAN_RESTORE,
          ACADEMIC_OFFER_READ,
          COURSE_READ,
          COURSE_CREATE,
          COURSE_UPDATE,
          COURSE_STATUS_UPDATE,
          COURSE_DELETE,
          COURSE_RESTORE,
          ENROLLMENT_PERIOD_READ,
          ENROLLMENT_PERIOD_CREATE,
          ENROLLMENT_PERIOD_UPDATE,
          ENROLLMENT_PERIOD_STATUS_UPDATE,
          ENROLLMENT_PERIOD_DELETE,
          ENROLLMENT_APPLICATION_READ,
          ENROLLMENT_DOCUMENT_REQUEST_CREATE,
          ENROLLMENT_ATTACHMENT_READ,
          ENROLLMENT_ATTACHMENT_UPLOAD,
          ENROLLMENT_ATTACHMENT_DELETE,
          ENROLLMENT_ATTACHMENT_REVIEW,
          ENROLLMENT_APPLICATION_APPROVE,
          ENROLLMENT_APPLICATION_REJECT,
          REPORT_OVERVIEW_READ,
          REPORT_INSTRUMENTS_READ,
          REPORT_TEACHERS_READ,
          REPORT_SPACE_RESULTS_READ,
          REPORT_STUDENT_HISTORY_READ,
          REPORT_APPLICATIONS_READ,
          REPORT_DEMOGRAPHICS_READ,
          COURSE_ENROLLMENT_PREREQUISITE_OVERRIDE,
          COURSE_ENROLLMENT_READ,
          COURSE_ENROLLMENT_CREATE,
          COURSE_ENROLLMENT_WITHDRAW,
          COURSE_ENROLLMENT_ACADEMIC_STATUS_UPDATE,
          COURSE_ENROLLMENT_GRADE_READ,
          COURSE_ENROLLMENT_GRADE_CREATE,
          COURSE_ENROLLMENT_GRADE_UPDATE,
          COURSE_ENROLLMENT_GRADE_DELETE,
          COURSE_ENROLLMENT_GRADE_PUBLISH,
          ENROLLMENT_APPLICATION_COURSE_READ,
          ENROLLMENT_APPLICATION_COURSE_ENROLL,
          ENROLLMENT_APPLICATION_COURSE_REJECT,
          COURSE_WAITLIST_READ ->
          true;
      default -> false;
    };
  }

  public boolean isConfigurable() {
    return true;
  }

  public Set<PermissionCode> requiredPermissions() {
    return PermissionDependencies.required(this);
  }

  public static Set<PermissionCode> withRequiredPermissions(final Set<PermissionCode> permissions) {
    return PermissionDependencies.expand(permissions);
  }

  public static PermissionCode fromCode(String code) {
    for (PermissionCode permission : values()) {
      if (permission.code.equals(code)) {
        return permission;
      }
    }

    throw new IllegalArgumentException(
        String.format(AuthorizationMessages.UNKNOWN_PERMISSION_CODE, code));
  }
}
