package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicCycleActivityResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherStudentCountResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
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
        COUNT(CASE WHEN enrollment.status IN (WITHDRAWN, ADMINISTRATIVELY_WITHDRAWN) THEN 1 END))
      FROM CourseEnrollment enrollment
      JOIN enrollment.course course
      JOIN course.academicYear academicYear
      """
          + VISIBLE_COURSES
          + """
            AND enrollment.institution.id = :institutionId
            AND academicYear.deletedAt IS NULL
            AND academicYear.year BETWEEN :firstYear AND :lastYear
          GROUP BY academicYear.year ORDER BY academicYear.year
          """)
  List<AcademicCycleActivityResponse> summarizeCycles(
      UUID institutionId, int firstYear, int lastYear, boolean allPaths, Set<UUID> paths);

  String TEACHER_ASSIGNMENTS =
      """
      FROM CourseClassTeacher assignment
      JOIN assignment.person person
      JOIN assignment.courseClass courseClass
      JOIN courseClass.course course
      """;

  String TEACHER_FILTERS =
      VISIBLE_COURSES
          + """
          AND assignment.institution.id = :institutionId
          AND course.academicYear.id = :academicYearId
          AND (:teacherId IS NULL OR person.id = :teacherId)
          AND (:search IS NULL OR locate(cast(:search as String),
            cast(function('unaccent_lower', concat(person.firstName, ' ', person.lastName)) as String)) > 0)
          """;

  @Query(
      value =
          """
          SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherStudentCountResponse(
            person.id, person.firstName, person.lastName, COUNT(DISTINCT enrollment.student.id))
          """
              + TEACHER_ASSIGNMENTS
              + """
          LEFT JOIN CourseEnrollment enrollment
            ON enrollment.courseClass.id = courseClass.id
              AND enrollment.institution.id = :institutionId AND enrollment.status IN (ENROLLED, COMPLETED)
          """
              + TEACHER_FILTERS
              + """
          GROUP BY person.id, person.firstName, person.lastName
          ORDER BY COUNT(DISTINCT enrollment.student.id) DESC, person.lastName, person.firstName, person.id
          """,
      countQuery = "SELECT COUNT(DISTINCT person.id) " + TEACHER_ASSIGNMENTS + TEACHER_FILTERS)
  Page<TeacherStudentCountResponse> countStudentsByTeacher(
      UUID institutionId,
      UUID academicYearId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable UUID teacherId,
      @Nullable String search,
      Pageable pageable);

  @Query(
      """
      SELECT COUNT(course) > 0
      FROM Course course
      WHERE course.institution.id = :institutionId
        AND course.academicYear.id = :academicYearId
        AND course.deletedAt IS NULL
        AND course.trainingPathId IN :paths
      """)
  boolean hasCoursesInPaths(UUID institutionId, UUID academicYearId, Set<UUID> paths);

  String REPORT_SUBJECT =
      """
        AND (:instrumentId IS NULL OR course.instrument.id = :instrumentId)
        AND (:teacherId IS NULL OR EXISTS (
          SELECT 1 FROM CourseClassTeacher assignment
          WHERE assignment.institution.id = :institutionId
            AND assignment.courseClass.id = courseClass.id AND assignment.person.id = :teacherId
        ))
      """;

  @EntityGraph(
      attributePaths = {
        "student.person",
        "courseClass",
        "course.instrument",
        "course.studyPlanSpace.academicSpace",
        "course.studyPlanSpace.academicLevel",
        "course.studyPlanSpace.studyPlan.trainingPath"
      })
  @Query(
      """
      SELECT enrollment FROM CourseEnrollment enrollment
      JOIN enrollment.course course JOIN enrollment.courseClass courseClass
      """
          + VISIBLE_COURSES
          + REPORT_SUBJECT
          + """
        AND enrollment.institution.id = :institutionId
        AND course.academicYear.id = :academicYearId
        AND (:classId IS NULL OR courseClass.id = :classId)
        AND ((:status IS NULL AND enrollment.status IN (ENROLLED, COMPLETED))
          OR enrollment.status = :status)
        AND (:academicStatus IS NULL OR enrollment.academicStatus = :academicStatus)
      ORDER BY enrollment.student.person.lastName, enrollment.student.person.firstName,
        enrollment.enrolledAt DESC, enrollment.id DESC
      """)
  Page<CourseEnrollment> findReportEnrollments(
      UUID institutionId,
      UUID academicYearId,
      @Nullable UUID instrumentId,
      @Nullable UUID teacherId,
      @Nullable UUID classId,
      @Nullable CourseEnrollmentStatus status,
      @Nullable AcademicEnrollmentStatus academicStatus,
      boolean allPaths,
      Set<UUID> paths,
      Pageable pageable);

  @EntityGraph(
      attributePaths = {
        "course.academicYear",
        "course.studyPlanSpace.academicSpace",
        "course.studyPlanSpace.studyPlan.trainingPath"
      })
  @Query(
      """
      SELECT courseClass FROM CourseClass courseClass JOIN courseClass.course course
      """
          + VISIBLE_COURSES
          + REPORT_SUBJECT
          + """
        AND courseClass.institution.id = :institutionId
        AND course.academicYear.id = :academicYearId
        AND (:classId IS NULL OR courseClass.id = :classId)
      ORDER BY course.studyPlanSpace.academicSpace.name, course.id, courseClass.classNumber, courseClass.id
      """)
  Page<CourseClass> findReportClasses(
      UUID institutionId,
      UUID academicYearId,
      @Nullable UUID instrumentId,
      @Nullable UUID teacherId,
      @Nullable UUID classId,
      boolean allPaths,
      Set<UUID> paths,
      Pageable pageable);

  @Query(
      """
      SELECT enrollment.courseClass.id AS classId, COUNT(DISTINCT enrollment.student.id) AS studentCount
      FROM CourseEnrollment enrollment
      WHERE enrollment.institution.id = :institutionId
        AND enrollment.courseClass.id IN :classIds AND enrollment.status IN (ENROLLED, COMPLETED)
      GROUP BY enrollment.courseClass.id
      """)
  List<ClassStudentCount> countEffectiveStudentsByClass(UUID institutionId, List<UUID> classIds);

  interface ClassStudentCount {
    UUID getClassId();

    long getStudentCount();
  }
}
