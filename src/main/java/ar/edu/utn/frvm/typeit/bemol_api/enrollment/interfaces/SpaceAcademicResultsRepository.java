package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultRow;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface SpaceAcademicResultsRepository extends Repository<CourseEnrollment, UUID> {

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultRow(
        studyPlanSpace.id,
        academicSpace.name,
        studyPlanSpace.displayOrder,
        trainingPath.id,
        trainingPath.name,
        studyPlan.id,
        studyPlan.name,
        studyPlan.versionNumber,
        academicLevel.id,
        academicLevel.name,
        academicLevel.displayOrder,
        student.id,
        person.firstName,
        person.lastName,
        person.documentNumber,
        student.fileNumber,
        enrollment.academicStatus,
        academicYear.year,
        enrollment.completedAt,
        enrollment.enrolledAt)
      FROM CourseEnrollment enrollment
      JOIN enrollment.student student
      JOIN student.person person
      JOIN enrollment.course course
      JOIN course.academicYear academicYear
      JOIN course.studyPlanSpace studyPlanSpace
      JOIN studyPlanSpace.academicSpace academicSpace
      LEFT JOIN studyPlanSpace.academicLevel academicLevel
      JOIN studyPlanSpace.studyPlan studyPlan
      JOIN studyPlan.trainingPath trainingPath
      WHERE enrollment.institution.id = :institutionId
        AND course.deletedAt IS NULL
        AND academicYear.deletedAt IS NULL
        AND studyPlan.deletedAt IS NULL
        AND enrollment.status IN (ENROLLED, COMPLETED)
        AND enrollment.academicStatus IN (REGULARIZED, PASSED, PROMOTED)
        AND (:allPaths = true OR course.trainingPathId IN :paths)
        AND (:academicYearId IS NULL OR academicYear.id = :academicYearId)
        AND (:trainingPathId IS NULL OR trainingPath.id = :trainingPathId)
        AND (:studyPlanId IS NULL OR studyPlan.id = :studyPlanId)
        AND (:academicLevelId IS NULL OR academicLevel.id = :academicLevelId)
        AND (:studyPlanSpaceId IS NULL OR studyPlanSpace.id = :studyPlanSpaceId)
      """)
  List<SpaceAcademicResultRow> findValidResults(
      UUID institutionId,
      @Nullable UUID academicYearId,
      @Nullable UUID trainingPathId,
      @Nullable UUID studyPlanId,
      @Nullable UUID academicLevelId,
      @Nullable UUID studyPlanSpaceId,
      boolean allPaths,
      Set<UUID> paths);
}
