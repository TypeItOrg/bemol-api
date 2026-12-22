package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.CourseClassTeacher;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherAssignedClassRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherClassEnrollmentRow;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface TeacherActivityReportRepository extends Repository<CourseClassTeacher, UUID> {

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherAssignedClassRow(
        person.id,
        person.firstName,
        person.lastName,
        person.documentNumber,
        courseClass.id,
        courseClass.classNumber,
        course.id,
        academicSpace.name,
        trainingPath.id,
        trainingPath.name,
        studyPlan.name,
        studyPlan.versionNumber,
        academicLevel.name,
        academicLevel.displayOrder,
        instrument.name,
        academicYear.year)
      FROM CourseClassTeacher assignment
      JOIN assignment.person person
      JOIN assignment.courseClass courseClass
      JOIN courseClass.course course
      JOIN course.academicYear academicYear
      JOIN course.studyPlanSpace studyPlanSpace
      JOIN studyPlanSpace.academicSpace academicSpace
      LEFT JOIN studyPlanSpace.academicLevel academicLevel
      LEFT JOIN course.instrument instrument
      JOIN studyPlanSpace.studyPlan studyPlan
      JOIN studyPlan.trainingPath trainingPath
      WHERE assignment.institution.id = :institutionId
        AND course.deletedAt IS NULL
        AND academicYear.deletedAt IS NULL
        AND studyPlan.deletedAt IS NULL
        AND course.academicYear.id = :academicYearId
        AND (:allPaths = true OR course.trainingPathId IN :paths)
        AND (:trainingPathId IS NULL OR trainingPath.id = :trainingPathId)
        AND (:teacherId IS NULL OR person.id = :teacherId)
      """)
  List<TeacherAssignedClassRow> findAssignedClasses(
      UUID institutionId,
      UUID academicYearId,
      @Nullable UUID trainingPathId,
      @Nullable UUID teacherId,
      boolean allPaths,
      Set<UUID> paths);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherClassEnrollmentRow(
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
  List<TeacherClassEnrollmentRow> findClassEnrollments(
      UUID institutionId, Collection<UUID> courseClassIds);
}
