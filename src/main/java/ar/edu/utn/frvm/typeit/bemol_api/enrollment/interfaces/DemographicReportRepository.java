package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicLevel;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface DemographicReportRepository extends Repository<AcademicLevel, UUID> {
  interface PopulationRow {
    UUID getPersonId();

    @Nullable LocalDate getBirthDate();

    @Nullable String getCountryName();

    @Nullable String getRecordedSex();

    @Nullable String getLevelName();

    @Nullable Boolean getSecondaryCompleted();
  }

  @Query(
      value =
          """
      WITH eligible AS (
        SELECT s.person_id, c.training_path_id, c.academic_level_id,
               ce.enrollment_application_id, ce.enrolled_at
        FROM course_enrollments ce
        JOIN courses c ON c.course_id = ce.course_id AND c.institution_id = :institutionId
        JOIN students s ON s.student_id = ce.student_id AND s.institution_id = :institutionId
        LEFT JOIN LATERAL (
          SELECT h.new_status
          FROM course_enrollment_histories h
          WHERE h.course_enrollment_id = ce.course_enrollment_id
            AND h.institution_id = :institutionId AND h.changed_at < :asOf
          ORDER BY h.changed_at DESC, h.course_enrollment_history_id DESC
          LIMIT 1
        ) history ON true
        WHERE ce.institution_id = :institutionId AND c.academic_year_id = :yearId
          AND (c.deleted_at IS NULL OR c.deleted_at >= :asOf)
          AND (:allPaths OR c.training_path_id IN (:paths))
          AND (CAST(:levelId AS uuid) IS NULL OR c.academic_level_id = :levelId)
          AND ce.enrolled_at >= :start AND ce.enrolled_at < :asOf
          AND COALESCE(history.new_status, CASE
            WHEN ce.withdrawn_at >= :asOf THEN 'ENROLLED'
            ELSE ce.status
          END) IN ('ENROLLED', 'COMPLETED')
      ), candidates AS (
        SELECT e.person_id, a.enrollment_application_id, 0 AS priority, e.enrolled_at AS recorded_at
        FROM eligible e
        JOIN enrollment_applications a ON a.enrollment_application_id = e.enrollment_application_id
          AND a.institution_id = :institutionId AND a.applicant_person_id = e.person_id
          AND a.academic_year_id = :yearId AND a.training_path_id = e.training_path_id
          AND a.status IN ('APPROVED', 'PROVISIONALLY_APPROVED') AND a.deleted_at IS NULL
        UNION
        SELECT e.person_id, a.enrollment_application_id, 1 AS priority,
          COALESCE(admission.occurred_at, a.resolved_at) AS recorded_at
        FROM eligible e
        JOIN enrollment_applications a ON a.institution_id = :institutionId
          AND a.applicant_person_id = e.person_id AND a.academic_year_id = :yearId
          AND a.training_path_id = e.training_path_id AND a.deleted_at IS NULL
        LEFT JOIN LATERAL (
          SELECT h.status, h.occurred_at
          FROM enrollment_admission_history h
          WHERE h.application_id = a.enrollment_application_id AND h.occurred_at < :asOf
          ORDER BY h.occurred_at DESC, h.id DESC
          LIMIT 1
        ) admission ON true
        WHERE e.enrollment_application_id IS NULL
          AND COALESCE(admission.status, a.status) IN ('APPROVED', 'PROVISIONALLY_APPROVED')
          AND COALESCE(admission.occurred_at, a.resolved_at) < :asOf
      ), ranked AS (
        SELECT c.*, dense_rank() OVER (
          PARTITION BY c.person_id ORDER BY c.priority, c.recorded_at DESC
        ) AS preference
        FROM candidates c
      ), schooling AS (
        SELECT r.person_id,
          CASE WHEN COUNT(*) = COUNT(b.secondary_completed)
            AND bool_and(b.secondary_completed) = bool_or(b.secondary_completed)
            THEN bool_and(b.secondary_completed) END AS completed
        FROM ranked r
        JOIN enrollment_applications a ON a.enrollment_application_id = r.enrollment_application_id
        LEFT JOIN enrollment_form_versions v ON v.id = a.form_version_id
        LEFT JOIN applicant_education_backgrounds b ON b.enrollment_application_id = a.enrollment_application_id
          AND b.deleted_at IS NULL AND (a.form_version_id IS NULL OR EXISTS (
            SELECT 1 FROM jsonb_array_elements(v.definition -> 'sections') section
            WHERE section ->> 'nativeBlock' = 'SCHOOLING'
          ))
        WHERE r.preference = 1
        GROUP BY r.person_id
      )
      SELECT DISTINCT p.person_id AS "personId", p.birth_date AS "birthDate", p.recorded_sex AS "recordedSex",
        country.name AS "countryName", l.name AS "levelName", schooling.completed AS "secondaryCompleted"
      FROM eligible e
      JOIN people p ON p.person_id = e.person_id AND p.institution_id = :institutionId AND NOT p.deleted
      LEFT JOIN countries country ON country.country_id = p.nationality_country_id
      LEFT JOIN academic_levels l ON l.academic_level_id = e.academic_level_id
      LEFT JOIN schooling ON schooling.person_id = p.person_id
      """,
      nativeQuery = true)
  List<PopulationRow> population(
      UUID institutionId,
      UUID yearId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable UUID levelId,
      Instant start,
      Instant asOf);

  @EntityGraph(attributePaths = {"studyPlan.trainingPath"})
  @Query(
      """
      SELECT level FROM AcademicLevel level
      WHERE EXISTS (
        SELECT 1 FROM Course course
        WHERE course.institution.id = :institutionId AND course.academicYear.id = :yearId
          AND course.academicLevelId = level.id AND course.deletedAt IS NULL
          AND (:allPaths = true OR course.trainingPathId IN :paths)
      )
      AND (:levelId IS NULL OR level.id = :levelId)
      AND (:search IS NULL OR lower(level.name) LIKE lower(concat('%', cast(:search as String), '%')))
      ORDER BY level.name, level.id
      """)
  Page<AcademicLevel> levels(
      UUID institutionId,
      UUID yearId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable UUID levelId,
      @Nullable String search,
      Pageable pageable);
}
