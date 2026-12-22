package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentAcademicTrajectoryRow;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface StudentAcademicTrajectoryRepository extends Repository<CourseEnrollment, UUID> {

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentAcademicTrajectoryRow(
        studyPlan.id,
        studyPlan.name,
        studyPlan.versionNumber,
        trainingPath.id,
        trainingPath.name,
        studyPlanSpace.id,
        academicSpace.name,
        academicLevel.name,
        academicLevel.displayOrder,
        studyPlanSpace.displayOrder,
        instrument.id,
        instrument.name,
        enrollment.academicStatus,
        academicYear.year,
        enrollment.completedAt,
        enrollment.enrolledAt)
      FROM CourseEnrollment enrollment
      JOIN enrollment.course course
      JOIN course.academicYear academicYear
      JOIN course.studyPlanSpace studyPlanSpace
      JOIN studyPlanSpace.academicSpace academicSpace
      LEFT JOIN studyPlanSpace.academicLevel academicLevel
      JOIN studyPlanSpace.studyPlan studyPlan
      JOIN studyPlan.trainingPath trainingPath
      LEFT JOIN course.instrument instrument
      WHERE enrollment.institution.id = :institutionId
        AND enrollment.student.id = :studentId
        AND course.deletedAt IS NULL
        AND academicYear.deletedAt IS NULL
        AND enrollment.status IN (ENROLLED, COMPLETED)
        AND enrollment.academicStatus IN (REGULARIZED, PASSED, PROMOTED)
        AND (:allPaths = true OR course.trainingPathId IN :paths)
      """)
  List<StudentAcademicTrajectoryRow> findValidAchievements(
      UUID institutionId, UUID studentId, boolean allPaths, Set<UUID> paths);
}
