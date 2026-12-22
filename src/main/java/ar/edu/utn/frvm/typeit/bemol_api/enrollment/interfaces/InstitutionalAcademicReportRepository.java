package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApprovedSpaceCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherStudentCountResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface InstitutionalAcademicReportRepository extends Repository<CourseEnrollment, UUID> {

  String VISIBLE_COURSES =
      """
      WHERE course.institution.id = :institutionId
        AND course.deletedAt IS NULL
        AND (:allPaths = true OR course.trainingPathId IN :paths)
      """;

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse(
        academicYear.year,
        COUNT(DISTINCT CASE WHEN enrollment.status IN (ENROLLED, COMPLETED) THEN enrollment.student.id END),
        COUNT(DISTINCT CASE WHEN enrollment.status IN (ENROLLED, COMPLETED) THEN course.id END),
        COUNT(CASE WHEN enrollment.status = ENROLLED THEN 1 END),
        COUNT(CASE WHEN enrollment.status = COMPLETED THEN 1 END),
        COUNT(CASE WHEN enrollment.status IN (WITHDRAWN, ADMINISTRATIVELY_WITHDRAWN) THEN 1 END),
        COUNT(DISTINCT CASE WHEN enrollment.academicStatus IN (PASSED, PROMOTED)
          THEN CONCAT(CAST(enrollment.student.id AS string), CAST(course.studyPlanSpace.id AS string)) END))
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
      FROM CourseClassTeacher assignment
      JOIN assignment.person person
      JOIN assignment.courseClass courseClass
      JOIN courseClass.course course
      LEFT JOIN CourseEnrollment enrollment
        ON enrollment.courseClass.id = courseClass.id AND enrollment.status IN (ENROLLED, COMPLETED)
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
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApprovedSpaceCountResponse(
        space.id, academicSpace.name, plan.name, plan.versionNumber, path.name, level.name,
        COUNT(DISTINCT enrollment.student.id))
      FROM CourseEnrollment enrollment
      JOIN enrollment.course course
      JOIN course.studyPlanSpace space
      JOIN space.academicSpace academicSpace
      JOIN space.studyPlan plan
      JOIN plan.trainingPath path
      LEFT JOIN space.academicLevel level
      """
          + VISIBLE_COURSES
          + """
            AND course.academicYear.id = :academicYearId
            AND enrollment.academicStatus IN (PASSED, PROMOTED)
          GROUP BY space.id, academicSpace.name, plan.name, plan.versionNumber, path.name, level.name
          ORDER BY COUNT(DISTINCT enrollment.student.id) DESC, academicSpace.name, path.name, space.id
          """)
  List<ApprovedSpaceCountResponse> countApprovalsBySpace(
      UUID institutionId, UUID academicYearId, boolean allPaths, Set<UUID> paths);
}
