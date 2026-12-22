package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.AcademicEnrollmentException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicEnrollmentExceptionRepository
    extends JpaRepository<AcademicEnrollmentException, UUID> {
  @EntityGraph(attributePaths = {"requiredStudyPlanSpace", "requiredStudyPlanSpace.academicSpace"})
  List<AcademicEnrollmentException> findByCourseEnrollment_IdOrderByAuthorizedAtAsc(
      UUID courseEnrollmentId);

  @EntityGraph(attributePaths = {"requiredStudyPlanSpace", "requiredStudyPlanSpace.academicSpace"})
  List<AcademicEnrollmentException> findByCourseEnrollment_IdInOrderByAuthorizedAtAsc(
      Collection<UUID> courseEnrollmentIds);
}
