package ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CoursePrerequisiteDecision;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoursePrerequisiteDecisionRepository
    extends JpaRepository<CoursePrerequisiteDecision, UUID> {
  Optional<CoursePrerequisiteDecision> findByInstitutionIdAndRequestId(
      UUID institutionId, UUID requestId);

  List<CoursePrerequisiteDecision> findByInstitutionIdAndSelectionIdInOrderByAuthorizedAtAscIdAsc(
      UUID institutionId, Collection<UUID> selectionIds);

  Optional<CoursePrerequisiteDecision> findByInstitutionIdAndEnrollmentId(
      UUID institutionId, UUID enrollmentId);
}
