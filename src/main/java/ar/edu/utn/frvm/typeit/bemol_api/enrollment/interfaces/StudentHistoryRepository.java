package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface StudentHistoryRepository extends Repository<CourseEnrollment, UUID> {
  String STUDENTS =
      """
      FROM students student
      JOIN people person ON person.person_id = student.person_id AND person.institution_id = :institutionId
      WHERE student.institution_id = :institutionId
        AND (CAST(:studentId AS uuid) IS NULL OR student.student_id = :studentId)
        AND (:allPaths OR EXISTS (
          SELECT 1 FROM course_enrollments ce JOIN courses c ON c.course_id = ce.course_id
          WHERE ce.student_id = student.student_id AND ce.institution_id = :institutionId
            AND c.institution_id = :institutionId AND c.training_path_id IN (:paths)
        ))
        AND (CAST(:search AS text) IS NULL
          OR strpos(bemol_normalize_text(concat(person.last_name, ' ', person.first_name)), :search) > 0
          OR strpos(bemol_normalize_text(concat(person.first_name, ' ', person.last_name)), :search) > 0
          OR strpos(bemol_normalize_text(student.file_number), :search) > 0)
      """;

  @Query(
      value =
          """
      SELECT student.student_id AS id, person.first_name AS "firstName",
             person.last_name AS "lastName", student.file_number AS "fileNumber"
      """
              + STUDENTS
              + " ORDER BY person.last_name, person.first_name, student.student_id",
      countQuery = "SELECT COUNT(*) " + STUDENTS,
      nativeQuery = true)
  Page<StudentRow> students(
      UUID institutionId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable UUID studentId,
      @Nullable String search,
      Pageable page);

  String HISTORY =
      """
      FROM course_enrollments ce
      JOIN courses c ON c.course_id = ce.course_id AND c.institution_id = :institutionId
      JOIN study_plan_spaces placement ON placement.study_plan_space_id = c.study_plan_space_id
        AND placement.institution_id = :institutionId
      JOIN study_plans plan ON plan.study_plan_id = placement.study_plan_id AND plan.institution_id = :institutionId
      JOIN training_paths path ON path.training_path_id = c.training_path_id AND path.institution_id = :institutionId
      JOIN academic_years cy ON cy.academic_year_id = c.academic_year_id AND cy.institution_id = :institutionId
      LEFT JOIN academic_levels level ON level.academic_level_id = placement.academic_level_id
      """;

  String SCOPED_HISTORY =
      """
      WHERE ce.institution_id = :institutionId AND ce.student_id = :studentId
        AND (:allPaths OR c.training_path_id IN (:paths))
        AND (CAST(:trainingPathId AS uuid) IS NULL OR c.training_path_id = :trainingPathId)
        AND (CAST(:planId AS uuid) IS NULL OR plan.study_plan_id = :planId)
        AND (CAST(:levelId AS uuid) IS NULL OR level.academic_level_id = :levelId)
      """;

  String RANKED_HISTORY =
      """
      WITH ranked AS (
        SELECT placement.study_plan_space_id AS "spaceId", space.name AS "spaceName",
          plan.name AS "studyPlanName", plan.version_number AS "studyPlanVersion",
          path.name AS "trainingPathName", level.name AS "academicLevelName",
          level.display_order AS "academicLevelNumber",
          cy.year AS "academicYear", cy.academic_year_id AS year_id, ce.academic_status AS "academicStatus",
          ROW_NUMBER() OVER (PARTITION BY placement.study_plan_space_id
            ORDER BY CASE WHEN ce.academic_status IN (:passing) THEN 2 ELSE 1 END DESC,
              COALESCE(ce.completed_at, ce.enrolled_at) DESC, ce.course_enrollment_id DESC) AS preference
      """
          + HISTORY
          + """
        JOIN academic_spaces space ON space.academic_space_id = placement.academic_space_id
          AND space.institution_id = :institutionId
      """
          + SCOPED_HISTORY
          + """
        AND ce.status IN (:effective) AND ce.academic_status IN (:achievements)
      )
      """;

  String VISIBLE_ACHIEVEMENTS =
      """
      FROM ranked
      WHERE preference = 1
        AND (CAST(:yearId AS uuid) IS NULL OR year_id = :yearId)
        AND (CAST(:result AS text) IS NULL OR "academicStatus" = :result)
      """;

  @Query(
      value =
          RANKED_HISTORY
              + """
      SELECT "spaceId", "spaceName", "studyPlanName", "studyPlanVersion", "trainingPathName",
             "academicLevelName", "academicLevelNumber", "academicYear", "academicStatus"
      """
              + VISIBLE_ACHIEVEMENTS
              + " ORDER BY \"academicYear\" DESC, \"trainingPathName\", \"studyPlanName\", \"spaceName\", \"spaceId\"",
      countQuery = RANKED_HISTORY + " SELECT COUNT(*) " + VISIBLE_ACHIEVEMENTS,
      nativeQuery = true)
  Page<AchievementRow> achievements(
      UUID institutionId,
      UUID studentId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable UUID trainingPathId,
      @Nullable UUID planId,
      @Nullable UUID levelId,
      @Nullable UUID yearId,
      @Nullable String result,
      List<String> passing,
      List<String> effective,
      List<String> achievements,
      Pageable page);

  String OPTIONS =
      HISTORY
          + """
      CROSS JOIN LATERAL (VALUES
        ('PATH', path.training_path_id, path.name),
        ('PLAN', plan.study_plan_id,
      """
          + ReportLevelSql.PLAN
          + """
        ),
        ('LEVEL', level.academic_level_id,
      """
          + ReportLevelSql.LABEL
          + """
        ),
        ('YEAR', cy.academic_year_id, cast(cy.year as text))
      ) option(kind, id, name)
      """
          + SCOPED_HISTORY
          + """
        AND option.kind = :kind AND option.id IS NOT NULL
        AND (CAST(:optionId AS uuid) IS NULL OR option.id = :optionId)
        AND (CAST(:search AS text) IS NULL OR strpos(bemol_normalize_text(option.name), :search) > 0)
      """;

  @Query(
      value =
          "SELECT DISTINCT option.id, option.name " + OPTIONS + " ORDER BY option.name, option.id",
      countQuery = "SELECT COUNT(DISTINCT option.id) " + OPTIONS,
      nativeQuery = true)
  Page<OptionRow> options(
      UUID institutionId,
      UUID studentId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable UUID trainingPathId,
      @Nullable UUID planId,
      @Nullable UUID levelId,
      String kind,
      @Nullable UUID optionId,
      @Nullable String search,
      Pageable page);

  interface StudentRow {
    UUID getId();

    String getFirstName();

    String getLastName();

    @Nullable String getFileNumber();
  }

  interface AchievementRow {
    UUID getSpaceId();

    String getSpaceName();

    String getStudyPlanName();

    int getStudyPlanVersion();

    String getTrainingPathName();

    @Nullable String getAcademicLevelName();

    @Nullable Integer getAcademicLevelNumber();

    int getAcademicYear();

    String getAcademicStatus();
  }

  interface OptionRow {
    UUID getId();

    String getName();
  }
}
