package ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.AcademicRequirementResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.CreateManualCourseEnrollmentRequest;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "course_prerequisite_decisions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class CoursePrerequisiteDecision {
  @Id
  @Column(name = "decision_id")
  private UUID id;

  @Column(nullable = false)
  private UUID institutionId;

  @Column(nullable = false)
  private UUID requestId;

  @Column(nullable = false)
  private UUID personId;

  private @Nullable UUID studentId;

  @Column(nullable = false)
  private UUID courseId;

  @Column(nullable = false)
  private UUID studyPlanSpaceId;

  private @Nullable UUID applicationId;
  private @Nullable UUID selectionId;
  private @Nullable UUID enrollmentId;

  @JdbcTypeCode(SqlTypes.JSON)
  private @Nullable CreateManualCourseEnrollmentRequest manualRequest;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false)
  private List<AcademicRequirementResponse> requirements;

  @Column(nullable = false, columnDefinition = "text")
  private String reason;

  @Column(nullable = false)
  private UUID authorityPersonId;

  @Column(nullable = false)
  private Instant authorizedAt;
}
