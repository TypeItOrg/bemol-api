package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CourseEnrollment;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseEnrollmentRepository extends JpaRepository<CourseEnrollment, UUID> {

  String INSTITUTIONAL_READ_SCOPE =
      " AND (:#{@scopedAuthorization.unrestricted('COURSE_ENROLLMENT_READ')} = true OR course.trainingPathId IN :#{@scopedAuthorization.paths('COURSE_ENROLLMENT_READ')})";

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @EntityGraph(attributePaths = {"student", "student.person", "course", "courseClass"})
  @Query(
      "SELECT enrollment FROM CourseEnrollment enrollment WHERE enrollment.id = :id AND enrollment.institution.id = :institutionId")
  Optional<CourseEnrollment> findByIdAndInstitutionIdForUpdate(
      @Param("id") UUID id, @Param("institutionId") UUID institutionId);

  @EntityGraph(attributePaths = {"student", "student.person", "course", "courseClass"})
  @Query(
      "SELECT enrollment FROM CourseEnrollment enrollment WHERE enrollment.id = :id AND enrollment.institution.id = :institutionId")
  Optional<CourseEnrollment> findByIdAndInstitutionId(
      @Param("id") UUID id, @Param("institutionId") UUID institutionId);

  @EntityGraph(attributePaths = {"student", "student.person", "course", "courseClass"})
  List<CourseEnrollment> findByInstitution_IdAndStudent_IdAndCourse_Id(
      UUID institutionId, UUID studentId, UUID courseId);

  Page<CourseEnrollment> findByInstitution_IdAndStudent_Id(
      UUID institutionId, UUID studentId, Pageable pageable);

  @EntityGraph(
      attributePaths = {
        "student",
        "student.person",
        "course",
        "course.studyPlanSpace.academicSpace",
        "course.studyPlanSpace.academicLevel",
        "course.studyPlanSpace.studyPlan.trainingPath",
        "course.instrument",
        "courseClass"
      })
  @Query(
      "SELECT enrollment FROM CourseEnrollment enrollment WHERE enrollment.institution.id = :institutionId AND enrollment.student.person.id = :personId"
          + " AND (:status IS NULL OR enrollment.status = :status)"
          + " AND (:academicStatus IS NULL OR enrollment.academicStatus = :academicStatus)")
  Page<CourseEnrollment> findByInstitutionIdAndStudentPersonId(
      @Param("institutionId") UUID institutionId,
      @Param("personId") UUID personId,
      @Param("status") @Nullable CourseEnrollmentStatus status,
      @Param("academicStatus") @Nullable AcademicEnrollmentStatus academicStatus,
      Pageable pageable);

  @EntityGraph(
      attributePaths = {
        "student",
        "student.person",
        "course",
        "course.studyPlanSpace.academicSpace",
        "course.studyPlanSpace.academicLevel",
        "course.studyPlanSpace.studyPlan.trainingPath",
        "course.instrument",
        "courseClass"
      })
  @Query(
      "SELECT enrollment FROM CourseEnrollment enrollment JOIN enrollment.course course WHERE enrollment.institution.id = :institutionId"
          + INSTITUTIONAL_READ_SCOPE
          + " AND (:status IS NULL OR enrollment.status = :status)"
          + " AND (:academicStatus IS NULL OR enrollment.academicStatus = :academicStatus)"
          + " AND (:academicYearId IS NULL OR course.academicYear.id = :academicYearId)"
          + " AND (:instrumentId IS NULL OR (course.instrument.id = :instrumentId AND course.deletedAt IS NULL))")
  Page<CourseEnrollment> findByInstitution_Id(
      UUID institutionId,
      @Param("status") @Nullable CourseEnrollmentStatus status,
      @Param("academicStatus") @Nullable AcademicEnrollmentStatus academicStatus,
      @Param("academicYearId") @Nullable UUID academicYearId,
      @Param("instrumentId") @Nullable UUID instrumentId,
      Pageable pageable);

  @Query(
      """
      SELECT new ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentEnrollmentCountResponse(
        instrument.id, instrument.name, instrument.icon,
        COUNT(DISTINCT CASE WHEN enrollment.status = ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus.ENROLLED THEN enrollment.student.id END),
        COUNT(DISTINCT enrollment.student.id))
      FROM Course course
      JOIN course.instrument instrument
      LEFT JOIN CourseEnrollment enrollment ON enrollment.course.id = course.id AND enrollment.institution.id = :institutionId
        AND enrollment.status IN (ENROLLED, COMPLETED)
      WHERE course.institution.id = :institutionId
        AND course.academicYear.id = :academicYearId
        AND course.deletedAt IS NULL
      """
          + INSTITUTIONAL_READ_SCOPE
          + " GROUP BY instrument.id, instrument.name, instrument.icon ORDER BY instrument.name, instrument.id")
  List<InstrumentEnrollmentCountResponse> countStudentsByInstrument(
      @Param("institutionId") UUID institutionId, @Param("academicYearId") UUID academicYearId);

  @Query(
      "SELECT enrollment FROM CourseEnrollment enrollment WHERE enrollment.institution.id = :institutionId AND enrollment.student.id = :studentId AND enrollment.course.id = :courseId AND enrollment.status = :status")
  Optional<CourseEnrollment> findByStudentAndCourseAndStatus(
      @Param("institutionId") UUID institutionId,
      @Param("studentId") UUID studentId,
      @Param("courseId") UUID courseId,
      @Param("status") CourseEnrollmentStatus status);

  @Query(
      "SELECT enrollment FROM CourseEnrollment enrollment WHERE enrollment.institution.id = :institutionId AND enrollment.enrollmentApplication.id = :applicationId AND enrollment.course.id = :courseId")
  Optional<CourseEnrollment> findByApplicationIdAndCourseId(
      @Param("institutionId") UUID institutionId,
      @Param("applicationId") UUID applicationId,
      @Param("courseId") UUID courseId);

  @Query(
      "SELECT enrollment FROM CourseEnrollment enrollment WHERE enrollment.institution.id = :institutionId AND enrollment.course.id = :courseId AND enrollment.status = :status")
  @EntityGraph(attributePaths = {"student", "student.person"})
  List<CourseEnrollment> findByCourseAndStatus(
      @Param("institutionId") UUID institutionId,
      @Param("courseId") UUID courseId,
      @Param("status") CourseEnrollmentStatus status);

  @Query(
      "SELECT COUNT(enrollment) > 0 FROM CourseEnrollment enrollment WHERE enrollment.institution.id = :institutionId AND enrollment.course.id = :courseId")
  boolean existsByCourseIncludingHistorical(
      @Param("institutionId") UUID institutionId, @Param("courseId") UUID courseId);

  @EntityGraph(
      attributePaths = {
        "student.person",
        "course.studyPlanSpace.academicSpace",
        "course.studyPlanSpace.academicLevel",
        "course.studyPlanSpace.studyPlan.trainingPath",
        "course.instrument",
        "courseClass"
      })
  @Query(
      "SELECT enrollment FROM CourseEnrollment enrollment WHERE enrollment.institution.id = :institutionId AND enrollment.courseClass.id = :classId AND EXISTS (SELECT assignment.id FROM CourseClassTeacher assignment WHERE assignment.institution.id = :institutionId AND assignment.person.id = :personId AND assignment.courseClass.id = enrollment.courseClass.id) ORDER BY enrollment.enrolledAt DESC, enrollment.id DESC")
  Page<CourseEnrollment> findForTeacherClass(
      @Param("institutionId") UUID institutionId,
      @Param("personId") UUID personId,
      @Param("classId") UUID classId,
      Pageable pageable);

  Optional<CourseEnrollment> findByInstitution_IdAndApplicationCourse_Id(
      UUID institutionId, UUID applicationCourseId);

  @EntityGraph(attributePaths = {"course", "course.studyPlanSpace"})
  @Query(
      """
      SELECT enrollment FROM CourseEnrollment enrollment
      WHERE enrollment.institution.id = :institutionId AND enrollment.student.person.id = :personId
        AND enrollment.course.studyPlanSpace.id IN :spaceIds
        AND enrollment.status IN (ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus.ENROLLED,
          ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus.COMPLETED)
      """)
  List<CourseEnrollment> findAcademicEvidence(
      UUID institutionId, UUID personId, java.util.Collection<UUID> spaceIds);
}
