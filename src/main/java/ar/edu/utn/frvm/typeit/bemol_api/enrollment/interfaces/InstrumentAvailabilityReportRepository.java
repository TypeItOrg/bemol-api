package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClass;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ActiveSlotAssignmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentClassEnrollmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentCourseClassRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentOptionRow;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface InstrumentAvailabilityReportRepository extends Repository<CourseClass, UUID> {

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentOptionRow(
        instrument.id,
        instrument.name,
        instrument.active)
      FROM Instrument instrument
      WHERE instrument.institution.id = :institutionId
        AND instrument.deletedAt IS NULL
        AND (:instrumentId IS NULL OR instrument.id = :instrumentId)
      ORDER BY instrument.name, instrument.id
      """)
  List<InstrumentOptionRow> findInstruments(UUID institutionId, @Nullable UUID instrumentId);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentCourseClassRow(
        instrument.id,
        instrument.name,
        courseClass.id,
        courseClass.classNumber,
        course.id,
        academicSpace.name,
        academicSpace.format,
        trainingPath.id,
        trainingPath.name,
        studyPlan.name,
        studyPlan.versionNumber,
        academicLevel.name,
        academicLevel.displayOrder)
      FROM CourseClass courseClass
      JOIN courseClass.course course
      JOIN course.instrument instrument
      JOIN course.academicYear academicYear
      JOIN course.studyPlanSpace studyPlanSpace
      JOIN studyPlanSpace.academicSpace academicSpace
      LEFT JOIN studyPlanSpace.academicLevel academicLevel
      JOIN studyPlanSpace.studyPlan studyPlan
      JOIN studyPlan.trainingPath trainingPath
      WHERE courseClass.institution.id = :institutionId
        AND course.deletedAt IS NULL
        AND academicYear.deletedAt IS NULL
        AND studyPlan.deletedAt IS NULL
        AND instrument.deletedAt IS NULL
        AND course.academicYear.id = :academicYearId
        AND (:allPaths = true OR course.trainingPathId IN :paths)
        AND (:trainingPathId IS NULL OR trainingPath.id = :trainingPathId)
        AND (:instrumentId IS NULL OR instrument.id = :instrumentId)
      """)
  List<InstrumentCourseClassRow> findInstrumentClasses(
      UUID institutionId,
      UUID academicYearId,
      @Nullable UUID trainingPathId,
      @Nullable UUID instrumentId,
      boolean allPaths,
      Set<UUID> paths);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentClassEnrollmentRow(
        enrollment.courseClass.id,
        enrollment.id,
        student.id,
        person.firstName,
        person.lastName,
        person.documentNumber,
        student.fileNumber,
        enrollment.status,
        enrollment.academicStatus)
      FROM CourseEnrollment enrollment
      JOIN enrollment.student student
      JOIN student.person person
      WHERE enrollment.institution.id = :institutionId
        AND enrollment.courseClass.id IN :courseClassIds
        AND enrollment.status IN (ENROLLED, COMPLETED)
      """)
  List<InstrumentClassEnrollmentRow> findClassEnrollments(
      UUID institutionId, Collection<UUID> courseClassIds);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ActiveSlotAssignmentRow(
        assignment.schedule.id,
        assignment.schedule.day.id,
        slot.id,
        person.firstName,
        person.lastName)
      FROM CourseEnrollmentSchedule assignment
      LEFT JOIN assignment.individualSlot slot
      JOIN assignment.courseEnrollment enrollment
      JOIN enrollment.student student
      JOIN student.person person
      WHERE assignment.institution.id = :institutionId
        AND assignment.releasedAt IS NULL
        AND assignment.schedule.day.id IN :dayIds
        AND enrollment.status = ENROLLED
      """)
  List<ActiveSlotAssignmentRow> findActiveSlotAssignments(
      UUID institutionId, Collection<UUID> dayIds);
}
