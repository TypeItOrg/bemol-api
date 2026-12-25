package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.Instrument;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportOptionResponse;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface InstrumentReportRepository extends Repository<Instrument, UUID> {
  String OFFER_IN_SCOPE =
      """
      FROM Instrument instrument
      LEFT JOIN Course course ON course.instrument.id = instrument.id
        AND course.institution.id = :institutionId
        AND course.academicYear.id = :academicYearId
        AND course.deletedAt IS NULL
        AND (:allPaths = true OR course.trainingPathId IN :paths)
      """;

  String VISIBLE_INSTRUMENTS =
      """
      WHERE instrument.institution.id = :institutionId
        AND (:instrumentId IS NULL OR instrument.id = :instrumentId)
        AND (:search IS NULL OR locate(cast(:search as String),
            cast(function('unaccent_lower', instrument.name) as String)) > 0)
        AND (course.id IS NOT NULL OR (
          instrument.active = true AND instrument.deletedAt IS NULL
          AND (:allPaths = true OR EXISTS (
            SELECT 1 FROM StudyPlanSpaceInstrument relation
              JOIN relation.studyPlanSpace space
              JOIN space.studyPlan plan
            WHERE relation.institution.id = :institutionId
              AND relation.instrument.id = instrument.id
              AND plan.institution.id = :institutionId
              AND plan.deletedAt IS NULL AND plan.status <> DRAFT
              AND plan.trainingPath.id IN :paths
          ))
        ))
      """;

  String COUNT_VISIBLE_INSTRUMENTS =
      "SELECT COUNT(DISTINCT instrument.id) " + OFFER_IN_SCOPE + VISIBLE_INSTRUMENTS;

  @Query(
      value =
          """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse(
        instrument.id, instrument.name, instrument.icon,
        COUNT(DISTINCT CASE WHEN enrollment.status = ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus.ENROLLED THEN enrollment.student.id END),
        COUNT(DISTINCT enrollment.student.id),
        COUNT(course.id) > 0)
      """
              + OFFER_IN_SCOPE
              + """
      LEFT JOIN CourseEnrollment enrollment ON enrollment.course.id = course.id
        AND enrollment.institution.id = :institutionId AND enrollment.status IN (ENROLLED, COMPLETED)
      """
              + VISIBLE_INSTRUMENTS
              + """
      GROUP BY instrument.id, instrument.name, instrument.icon
      ORDER BY COUNT(DISTINCT enrollment.student.id) DESC, instrument.name, instrument.id
      """,
      countQuery = COUNT_VISIBLE_INSTRUMENTS)
  Page<InstrumentEnrollmentCountResponse> summarize(
      UUID institutionId,
      UUID academicYearId,
      @Nullable UUID instrumentId,
      @Nullable String search,
      boolean allPaths,
      Set<UUID> paths,
      Pageable pageable);

  @Query(
      value =
          """
      SELECT DISTINCT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentReportOptionResponse(
        instrument.id, instrument.name)
      """
              + OFFER_IN_SCOPE
              + VISIBLE_INSTRUMENTS
              + " ORDER BY instrument.name ASC, instrument.id ASC",
      countQuery = COUNT_VISIBLE_INSTRUMENTS)
  Page<InstrumentReportOptionResponse> options(
      UUID institutionId,
      UUID academicYearId,
      @Nullable UUID instrumentId,
      @Nullable String search,
      boolean allPaths,
      Set<UUID> paths,
      Pageable pageable);
}
