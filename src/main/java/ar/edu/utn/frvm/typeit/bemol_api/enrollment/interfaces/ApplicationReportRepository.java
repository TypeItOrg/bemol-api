package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ApplicationReportRepository extends Repository<EnrollmentApplication, UUID> {
  String SCOPE =
      """
      FROM enrollment_applications a
      JOIN people person ON person.person_id = a.applicant_person_id AND person.institution_id = a.institution_id
      JOIN training_paths path ON path.training_path_id = a.training_path_id AND path.institution_id = a.institution_id
      LEFT JOIN enrollment_periods period ON period.enrollment_period_id = a.enrollment_period_id
        AND period.institution_id = a.institution_id
      LEFT JOIN LATERAL (
        SELECT min(h.occurred_at) AS submitted_at
        FROM enrollment_admission_history h
        WHERE h.application_id = a.enrollment_application_id AND h.status = 'SUBMITTED'
      ) submitted ON TRUE
      WHERE a.institution_id = :institutionId AND a.deleted_at IS NULL
        AND a.status IN ('SUBMITTED', 'PROVISIONALLY_APPROVED', 'APPROVED', 'REJECTED')
        AND COALESCE(a.academic_year_id, period.academic_year_id) = :yearId
        AND (:allPaths OR a.training_path_id IN (:paths))
        AND (CAST(:status AS text) IS NULL OR a.status = :status)
        AND ((submitted.submitted_at >= :startsAt AND submitted.submitted_at < :endsBefore)
          OR (submitted.submitted_at IS NULL AND a.created_at >= :startsAt AND a.created_at < :endsBefore))
      """;

  String SELECTIONS =
      """
      JOIN enrollment_application_courses selection ON selection.enrollment_application_id = a.enrollment_application_id
        AND selection.institution_id = a.institution_id
      JOIN courses course ON course.course_id = selection.course_id AND course.institution_id = a.institution_id
        AND course.training_path_id = a.training_path_id
      JOIN study_plan_spaces placement ON placement.study_plan_space_id = course.study_plan_space_id
        AND placement.institution_id = a.institution_id
      JOIN study_plans plan ON plan.study_plan_id = placement.study_plan_id AND plan.institution_id = a.institution_id
      JOIN academic_spaces space ON space.academic_space_id = placement.academic_space_id AND space.institution_id = a.institution_id
      LEFT JOIN academic_levels level ON level.academic_level_id = placement.academic_level_id
        AND level.study_plan_id = plan.study_plan_id
      """;

  String FILTERED =
      SCOPE
          + """
        AND (CAST(:levelId AS uuid) IS NULL OR EXISTS (
          SELECT 1 FROM enrollment_application_courses selection
          JOIN courses course ON course.course_id = selection.course_id AND course.institution_id = a.institution_id
            AND course.training_path_id = a.training_path_id
          JOIN study_plan_spaces placement ON placement.study_plan_space_id = course.study_plan_space_id
            AND placement.institution_id = a.institution_id
          WHERE selection.enrollment_application_id = a.enrollment_application_id AND selection.institution_id = a.institution_id
            AND placement.academic_level_id = :levelId
        ))
      """;

  String ATTRIBUTES =
      """
      LEFT JOIN countries country ON country.country_id = person.nationality_country_id
      LEFT JOIN enrollment_form_versions form ON form.id = a.form_version_id AND form.institution_id = a.institution_id
      LEFT JOIN applicant_education_backgrounds schooling ON schooling.enrollment_application_id = a.enrollment_application_id
        AND schooling.deleted_at IS NULL
      LEFT JOIN applicant_preferences preference ON preference.enrollment_application_id = a.enrollment_application_id
        AND preference.deleted_at IS NULL
      """;

  String MATCHED =
      """
      WITH matched AS (SELECT a.enrollment_application_id AS id
      """
          + FILTERED
          + ") ";

  @Query(
      value =
          MATCHED
              + """
      SELECT a.enrollment_application_id AS id, person.first_name AS "firstName",
        person.last_name AS "lastName", person.document_number AS "documentNumber",
        person.birth_date AS "birthDate", person.recorded_sex AS "recordedSex",
        country.name AS nationality, path.name AS "trainingPath", a.status AS status,
        CASE WHEN a.form_version_id IS NULL OR form.definition -> 'sections' @> '[{"nativeBlock":"SCHOOLING"}]'
          THEN schooling.secondary_completed END AS "secondaryCompleted",
        CASE WHEN a.form_version_id IS NULL OR form.definition -> 'sections' @> '[{"nativeBlock":"PREFERENCES"}]'
          OR form.definition -> 'sections' @> '[{"nativeBlock":"PREFERRED_SHIFT"}]'
          THEN NULLIF(btrim(preference.preferred_shift), '') END AS "preferredShift",
        CASE WHEN form.definition -> 'sections' @> '[{"nativeBlock":"MEDIA_CONSENT_V1"}]'
          THEN preference.media_consent END AS "mediaConsent"
      FROM matched
      JOIN enrollment_applications a ON a.enrollment_application_id = matched.id
      JOIN people person ON person.person_id = a.applicant_person_id AND person.institution_id = a.institution_id
      JOIN training_paths path ON path.training_path_id = a.training_path_id AND path.institution_id = a.institution_id
      """
              + ATTRIBUTES
              + " ORDER BY person.last_name, person.first_name, a.enrollment_application_id",
      countQuery = MATCHED + "SELECT count(*) FROM matched",
      nativeQuery = true)
  Page<Row> applications(
      UUID institutionId,
      UUID yearId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable String status,
      @Nullable UUID levelId,
      Instant startsAt,
      Instant endsBefore,
      Pageable page);

  @Query(
      value =
          """
      SELECT a.enrollment_application_id AS "applicationId", selection.enrollment_application_course_id AS id,
        space.name AS "spaceName", level.name AS "levelName", plan.name AS "planName",
        plan.version_number AS "planVersion", instrument.name AS "instrumentName"
      FROM enrollment_applications a
      """
              + SELECTIONS
              + """
      LEFT JOIN instruments instrument ON instrument.instrument_id = course.instrument_id
        AND instrument.institution_id = a.institution_id
      WHERE a.institution_id = :institutionId AND a.enrollment_application_id IN (:ids)
      ORDER BY a.enrollment_application_id, level.display_order NULLS LAST, placement.display_order, selection.enrollment_application_course_id
      """,
      nativeQuery = true)
  List<Association> associations(UUID institutionId, List<UUID> ids);

  String LEVELS =
      """
      WITH matched AS (SELECT a.enrollment_application_id AS id
      """
          + SCOPE
          + """
      )
      SELECT DISTINCT level.academic_level_id AS id, concat(level.name, ' · ', plan.name, ' · v', plan.version_number, ' · ', path.name) AS name
      FROM matched JOIN enrollment_applications a ON a.enrollment_application_id = matched.id
      JOIN training_paths path ON path.training_path_id = a.training_path_id AND path.institution_id = a.institution_id
      """
          + SELECTIONS
          + """
      WHERE level.academic_level_id IS NOT NULL
        AND (CAST(:levelId AS uuid) IS NULL OR level.academic_level_id = :levelId)
        AND (CAST(:search AS text) IS NULL OR strpos(bemol_normalize_text(concat(level.name, ' ', plan.name, ' ', path.name)),
          bemol_normalize_text(:search)) > 0)
      """;

  @Query(
      value = LEVELS + " ORDER BY name, id",
      countQuery = "SELECT count(*) FROM (" + LEVELS + ") matched_levels",
      nativeQuery = true)
  Page<Level> levels(
      UUID institutionId,
      UUID yearId,
      boolean allPaths,
      Set<UUID> paths,
      @Nullable String status,
      Instant startsAt,
      Instant endsBefore,
      @Nullable UUID levelId,
      @Nullable String search,
      Pageable page);

  interface Row {
    UUID getId();

    String getFirstName();

    String getLastName();

    String getDocumentNumber();

    @Nullable LocalDate getBirthDate();

    @Nullable String getRecordedSex();

    @Nullable String getNationality();

    String getTrainingPath();

    String getStatus();

    @Nullable Boolean getSecondaryCompleted();

    @Nullable String getPreferredShift();

    @Nullable Boolean getMediaConsent();
  }

  interface Association {
    UUID getApplicationId();

    UUID getId();

    String getSpaceName();

    @Nullable String getLevelName();

    String getPlanName();

    int getPlanVersion();

    @Nullable String getInstrumentName();
  }

  interface Level {
    UUID getId();

    String getName();
  }
}
