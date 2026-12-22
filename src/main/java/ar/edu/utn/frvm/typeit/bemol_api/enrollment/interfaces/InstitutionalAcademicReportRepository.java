package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicReportCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherStudentCountResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface InstitutionalAcademicReportRepository extends Repository<CourseEnrollment, UUID> {

  String VISIBLE_COURSES =
      """
      WHERE enrollment.institution.id = :institutionId
        AND course.deletedAt IS NULL
        AND (:allPaths = true OR course.trainingPathId IN :paths)
      """;

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse(
        academicYear.year,
        COUNT(DISTINCT enrollment.student.id),
        COUNT(DISTINCT course.id),
        COUNT(CASE WHEN enrollment.status = ENROLLED THEN 1 END),
        COUNT(CASE WHEN enrollment.status = COMPLETED THEN 1 END),
        COUNT(CASE WHEN enrollment.status IN (WITHDRAWN, ADMINISTRATIVELY_WITHDRAWN) THEN 1 END),
        COUNT(CASE WHEN enrollment.academicStatus = PASSED THEN 1 END))
      FROM CourseEnrollment enrollment
      JOIN enrollment.course course
      JOIN course.academicYear academicYear
      """
          + VISIBLE_COURSES
          + """
            AND academicYear.deletedAt IS NULL
            AND academicYear.year BETWEEN :firstYear AND :lastYear
          GROUP BY academicYear.year ORDER BY academicYear.year
          """)
  List<AcademicCycleActivityResponse> summarizeCycles(
      UUID institutionId, int firstYear, int lastYear, boolean allPaths, Set<UUID> paths);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherStudentCountResponse(
        person.id, person.firstName, person.lastName, COUNT(DISTINCT enrollment.student.id))
      FROM CourseEnrollment enrollment
      JOIN enrollment.course course
      JOIN CourseClassTeacher assignment
        ON assignment.courseClass.id = enrollment.courseClass.id AND assignment.institution.id = :institutionId
      JOIN assignment.person person
      """
          + VISIBLE_COURSES
          + """
            AND course.academicYear.id = :academicYearId
          GROUP BY person.id, person.firstName, person.lastName
          ORDER BY COUNT(DISTINCT enrollment.student.id) DESC, person.lastName, person.firstName, person.id
          """)
  List<TeacherStudentCountResponse> countStudentsByTeacher(
      UUID institutionId, UUID academicYearId, boolean allPaths, Set<UUID> paths);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicReportCountResponse(
        academicSpace.id, academicSpace.name, COUNT(enrollment.id))
      FROM CourseEnrollment enrollment
      JOIN enrollment.course course
      JOIN course.studyPlanSpace.academicSpace academicSpace
      """
          + VISIBLE_COURSES
          + """
            AND course.academicYear.id = :academicYearId
            AND enrollment.academicStatus = PASSED
          GROUP BY academicSpace.id, academicSpace.name
          ORDER BY COUNT(enrollment.id) DESC, academicSpace.name, academicSpace.id
          """)
  List<AcademicReportCountResponse> countApprovalsBySpace(
      UUID institutionId, UUID academicYearId, boolean allPaths, Set<UUID> paths);
}
