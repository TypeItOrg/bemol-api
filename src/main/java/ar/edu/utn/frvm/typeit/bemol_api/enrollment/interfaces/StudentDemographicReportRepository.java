package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicLevelOptionResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PersonEducationFallbackRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicEnrollmentRow;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface StudentDemographicReportRepository extends Repository<CourseEnrollment, UUID> {

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicEnrollmentRow(
        student.id,
        person.id,
        person.birthDate,
        person.sex,
        nationality.name,
        academicLevel.id,
        academicLevel.name,
        academicLevel.displayOrder,
        education.currentlyStudying,
        education.educationLevel,
        education.secondaryCompleted)
      FROM CourseEnrollment enrollment
      JOIN enrollment.student student
      JOIN student.person person
      LEFT JOIN person.nationalityCountry nationality
      JOIN enrollment.course course
      JOIN course.academicYear academicYear
      JOIN course.studyPlanSpace studyPlanSpace
      LEFT JOIN studyPlanSpace.academicLevel academicLevel
      JOIN studyPlanSpace.studyPlan studyPlan
      JOIN studyPlan.trainingPath trainingPath
      LEFT JOIN enrollment.enrollmentApplication application
      LEFT JOIN application.educationBackground education
      WHERE enrollment.institution.id = :institutionId
        AND course.deletedAt IS NULL
        AND academicYear.deletedAt IS NULL
        AND studyPlan.deletedAt IS NULL
        AND enrollment.status IN (ENROLLED, COMPLETED)
        AND course.academicYear.id = :academicYearId
        AND (:allPaths = true OR course.trainingPathId IN :paths)
        AND (:trainingPathId IS NULL OR trainingPath.id = :trainingPathId)
        AND (:academicLevelId IS NULL OR academicLevel.id = :academicLevelId)
      """)
  List<StudentDemographicEnrollmentRow> findEffectiveEnrollments(
      UUID institutionId,
      UUID academicYearId,
      @Nullable UUID trainingPathId,
      @Nullable UUID academicLevelId,
      boolean allPaths,
      Set<UUID> paths);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PersonEducationFallbackRow(
        application.applicantPerson.id,
        education.currentlyStudying,
        education.educationLevel,
        education.secondaryCompleted,
        application.createdAt)
      FROM EnrollmentApplication application
      JOIN application.educationBackground education
      WHERE application.institution.id = :institutionId
        AND application.deletedAt IS NULL
        AND application.applicantPerson.id IN :personIds
      ORDER BY application.createdAt DESC, application.id DESC
      """)
  List<PersonEducationFallbackRow> findFallbackEducationByPeople(
      UUID institutionId, Collection<UUID> personIds);

  @Query(
      """
      SELECT DISTINCT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicLevelOptionResponse(
        level.id,
        level.name,
        level.displayOrder)
      FROM AcademicLevel level
      JOIN level.studyPlan studyPlan
      WHERE studyPlan.institution.id = :institutionId
        AND studyPlan.deletedAt IS NULL
        AND (:allPaths = true OR studyPlan.trainingPath.id IN :paths)
        AND (:trainingPathId IS NULL OR studyPlan.trainingPath.id = :trainingPathId)
      ORDER BY level.displayOrder, level.name, level.id
      """)
  List<DemographicLevelOptionResponse> findAvailableLevels(
      UUID institutionId, @Nullable UUID trainingPathId, boolean allPaths, Set<UUID> paths);
}
