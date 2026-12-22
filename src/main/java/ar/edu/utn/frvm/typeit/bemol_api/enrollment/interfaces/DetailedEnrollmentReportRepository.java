package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.EnrollmentApplication;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentApplicationRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentCourseRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentLevelOptionResponse;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface DetailedEnrollmentReportRepository
    extends Repository<EnrollmentApplication, UUID> {

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentApplicationRow(
        application.id,
        application.status,
        academicYear.year,
        person.firstName,
        person.lastName,
        person.documentNumber,
        person.birthDate,
        person.sex,
        nationality.name,
        education.currentlyStudying,
        education.educationLevel,
        education.secondaryCompleted,
        trainingPath.id,
        trainingPath.name,
        preference.preferredShift,
        preference.allowsImageUse)
      FROM EnrollmentApplication application
      JOIN application.applicantPerson person
      LEFT JOIN person.nationalityCountry nationality
      JOIN application.trainingPath trainingPath
      LEFT JOIN application.academicYear academicYear
      LEFT JOIN application.educationBackground education
      LEFT JOIN application.preference preference
      WHERE application.institution.id = :institutionId
        AND application.deletedAt IS NULL
        AND (:allPaths = true OR application.trainingPathId IN :paths)
        AND (:academicYearId IS NULL OR academicYear.id = :academicYearId)
        AND (:trainingPathId IS NULL OR application.trainingPathId = :trainingPathId)
        AND (:status IS NULL OR application.status = :status)
        AND (:academicLevelId IS NULL OR EXISTS (
              SELECT 1
              FROM EnrollmentApplicationCourse appCourse
              JOIN appCourse.course course
              WHERE appCourse.enrollmentApplication.id = application.id
                AND course.deletedAt IS NULL
                AND course.academicLevelId = :academicLevelId
            ))
      """)
  List<DetailedEnrollmentApplicationRow> findApplications(
      UUID institutionId,
      @Nullable UUID academicYearId,
      @Nullable UUID trainingPathId,
      @Nullable UUID academicLevelId,
      @Nullable EnrollmentApplicationStatus status,
      boolean allPaths,
      Set<UUID> paths);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentCourseRow(
        appCourse.enrollmentApplication.id,
        course.id,
        academicSpace.name,
        academicLevel.id,
        academicLevel.name,
        academicLevel.displayOrder,
        instrument.name,
        appCourse.status)
      FROM EnrollmentApplicationCourse appCourse
      JOIN appCourse.course course
      JOIN course.studyPlanSpace studyPlanSpace
      JOIN studyPlanSpace.academicSpace academicSpace
      LEFT JOIN studyPlanSpace.academicLevel academicLevel
      LEFT JOIN course.instrument instrument
      WHERE appCourse.institution.id = :institutionId
        AND course.deletedAt IS NULL
        AND appCourse.enrollmentApplication.id IN :applicationIds
      """)
  List<DetailedEnrollmentCourseRow> findApplicationCourses(
      UUID institutionId, Collection<UUID> applicationIds);

  @Query(
      """
      SELECT DISTINCT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentLevelOptionResponse(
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
  List<DetailedEnrollmentLevelOptionResponse> findAvailableLevels(
      UUID institutionId, @Nullable UUID trainingPathId, boolean allPaths, Set<UUID> paths);
}
