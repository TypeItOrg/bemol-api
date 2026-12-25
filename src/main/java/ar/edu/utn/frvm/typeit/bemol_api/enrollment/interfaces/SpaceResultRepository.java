package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApprovedSpaceCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceResultStudentResponse;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface SpaceResultRepository extends Repository<CourseEnrollment, UUID> {
  String RESULT_ROWS =
      """
      FROM CourseEnrollment enrollment
      JOIN enrollment.course course
      JOIN course.studyPlanSpace space
      JOIN space.academicSpace academicSpace
      JOIN space.studyPlan plan
      JOIN plan.trainingPath path
      LEFT JOIN space.academicLevel level
      """;

  String RESULT_FILTERS =
      InstitutionalAcademicReportRepository.VISIBLE_COURSES
          + """
        AND course.academicYear.id = :academicYearId
        AND enrollment.institution.id = :institutionId
        AND enrollment.status IN (ENROLLED, COMPLETED)
        AND enrollment.academicStatus IN (REGULARIZED, PASSED, PROMOTED)
        AND (:planId IS NULL OR plan.id = :planId)
        AND (:levelId IS NULL OR level.id = :levelId)
        AND (:spaceId IS NULL OR space.id = :spaceId)
      """;

  String SEARCH =
      """
        AND (:search IS NULL OR locate(cast(:search as String),
          cast(function('unaccent_lower', academicSpace.name) as String)) > 0)
      """;

  @Query(
      value =
          """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ApprovedSpaceCountResponse(
        space.id, academicSpace.name, plan.name, plan.versionNumber, path.name, level.name,
        COUNT(DISTINCT CASE WHEN enrollment.academicStatus IN (PASSED, PROMOTED) THEN enrollment.student.id END),
        COUNT(DISTINCT CASE WHEN enrollment.academicStatus = REGULARIZED THEN enrollment.student.id END))
      """
              + RESULT_ROWS
              + RESULT_FILTERS
              + SEARCH
              + """
      GROUP BY space.id, academicSpace.name, plan.name, plan.versionNumber, path.name, level.name
      ORDER BY COUNT(DISTINCT CASE WHEN enrollment.academicStatus IN (PASSED, PROMOTED) THEN enrollment.student.id END) DESC,
        academicSpace.name, path.name, space.id
      """,
      countQuery = "SELECT COUNT(DISTINCT space.id) " + RESULT_ROWS + RESULT_FILTERS + SEARCH)
  Page<ApprovedSpaceCountResponse> countApprovalsBySpace(
      UUID institutionId,
      UUID academicYearId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable UUID planId,
      @Nullable UUID levelId,
      @Nullable UUID spaceId,
      @Nullable String search,
      Pageable page);

  String PERSON_JOIN = " JOIN enrollment.student student JOIN student.person person ";
  String CATEGORY =
      """
        AND ((:approved = true AND enrollment.academicStatus IN (PASSED, PROMOTED))
          OR (:approved = false AND enrollment.academicStatus = REGULARIZED))
      """;
  String LATEST =
      """
        AND NOT EXISTS (
          SELECT 1 FROM CourseEnrollment other JOIN other.course otherCourse
          WHERE other.institution.id = :institutionId AND otherCourse.institution.id = :institutionId
            AND otherCourse.deletedAt IS NULL AND otherCourse.academicYear.id = :academicYearId
            AND otherCourse.studyPlanSpace.id = space.id AND other.student.id = student.id
            AND other.status IN (ENROLLED, COMPLETED)
            AND ((:approved = true AND other.academicStatus IN (PASSED, PROMOTED))
              OR (:approved = false AND other.academicStatus = REGULARIZED))
            AND (coalesce(other.completedAt, other.enrolledAt) > coalesce(enrollment.completedAt, enrollment.enrolledAt)
              OR (coalesce(other.completedAt, other.enrolledAt) = coalesce(enrollment.completedAt, enrollment.enrolledAt)
                AND other.id > enrollment.id))
        )
      """;

  @Query(
      value =
          """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceResultStudentResponse(
        student.id, person.firstName, person.lastName, enrollment.academicStatus)
      """
              + RESULT_ROWS
              + PERSON_JOIN
              + RESULT_FILTERS
              + CATEGORY
              + LATEST
              + " ORDER BY person.lastName, person.firstName, student.id",
      countQuery =
          "SELECT COUNT(DISTINCT enrollment.student.id) "
              + RESULT_ROWS
              + PERSON_JOIN
              + RESULT_FILTERS
              + CATEGORY)
  Page<SpaceResultStudentResponse> roster(
      UUID institutionId,
      UUID academicYearId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable UUID planId,
      @Nullable UUID levelId,
      UUID spaceId,
      boolean approved,
      Pageable page);
}
