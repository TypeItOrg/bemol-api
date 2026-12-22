package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.StudentAcademicTrajectoryRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentAcademicTrajectoryItemResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentAcademicTrajectoryResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentAcademicTrajectoryRow;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.PersonNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.StudentRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetStudentAcademicTrajectoryReportUseCase {
  private static final Comparator<StudentAcademicTrajectoryRow> DISPLAY_ORDER =
      Comparator.comparing(
              StudentAcademicTrajectoryRow::trainingPathName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(StudentAcademicTrajectoryRow::studyPlanName, String.CASE_INSENSITIVE_ORDER)
          .thenComparingInt(StudentAcademicTrajectoryRow::studyPlanVersion)
          .thenComparing(
              StudentAcademicTrajectoryRow::academicLevelOrder,
              Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparingInt(StudentAcademicTrajectoryRow::spaceDisplayOrder)
          .thenComparing(
              StudentAcademicTrajectoryRow::academicSpaceName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(
              StudentAcademicTrajectoryRow::instrumentName,
              Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
          .thenComparingInt(StudentAcademicTrajectoryRow::academicYear);

  private final StudentRepository students;
  private final StudentAcademicTrajectoryRepository trajectoryRepository;
  private final ScopedAuthorizationService authorization;

  @Transactional(readOnly = true)
  public StudentAcademicTrajectoryResponse execute(final UUID institutionId, final UUID studentId) {
    final var student =
        students
            .findByIdAndInstitution_Id(studentId, institutionId)
            .orElseThrow(PersonNotFoundException::new);
    final var person = student.getPerson();
    final String studentName = person.getFirstName() + " " + person.getLastName();

    final var access = authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ);
    final boolean allPaths = access.institutional();

    if (!allPaths && access.trainingPathIds().isEmpty()) {
      return new StudentAcademicTrajectoryResponse(
          student.getId(),
          studentName,
          person.getDocumentNumber(),
          student.getFileNumber(),
          0,
          0,
          0,
          0,
          List.of());
    }

    final var paths = allPaths ? Set.of(new UUID(0, 0)) : access.trainingPathIds();
    final var rows =
        trajectoryRepository.findValidAchievements(institutionId, studentId, allPaths, paths);
    final var items = resolveDistinctAchievements(rows);

    int regularized = 0;
    int passed = 0;
    int promoted = 0;
    for (final var item : items) {
      if (item.academicStatus() == AcademicEnrollmentStatus.REGULARIZED) {
        regularized++;
      } else if (item.academicStatus() == AcademicEnrollmentStatus.PASSED) {
        passed++;
      } else if (item.academicStatus() == AcademicEnrollmentStatus.PROMOTED) {
        promoted++;
      }
    }

    return new StudentAcademicTrajectoryResponse(
        student.getId(),
        studentName,
        person.getDocumentNumber(),
        student.getFileNumber(),
        items.size(),
        regularized,
        passed,
        promoted,
        items);
  }

  static List<StudentAcademicTrajectoryItemResponse> resolveDistinctAchievements(
      final List<StudentAcademicTrajectoryRow> rows) {
    final Map<SpaceKey, StudentAcademicTrajectoryRow> bestBySpace = new LinkedHashMap<>();

    for (final var candidate : rows) {
      final var key =
          new SpaceKey(
              candidate.studyPlanId(), candidate.studyPlanSpaceId(), candidate.instrumentId());
      final var existing = bestBySpace.get(key);
      if (existing == null || isBetterAchievement(candidate, existing)) {
        bestBySpace.put(key, candidate);
      }
    }

    return bestBySpace.values().stream()
        .sorted(DISPLAY_ORDER)
        .map(StudentAcademicTrajectoryRow::toItemResponse)
        .toList();
  }

  private static boolean isBetterAchievement(
      final StudentAcademicTrajectoryRow candidate, final StudentAcademicTrajectoryRow current) {
    final int candidateRank = achievementRank(candidate.academicStatus());
    final int currentRank = achievementRank(current.academicStatus());
    if (candidateRank != currentRank) {
      return candidateRank > currentRank;
    }

    if (candidate.academicYear() != current.academicYear()) {
      return candidate.academicYear() > current.academicYear();
    }

    final Instant candidateCompleted =
        candidate.completedAt() == null ? Instant.EPOCH : candidate.completedAt();
    final Instant currentCompleted =
        current.completedAt() == null ? Instant.EPOCH : current.completedAt();
    final int completedCompare = candidateCompleted.compareTo(currentCompleted);
    if (completedCompare != 0) {
      return completedCompare > 0;
    }

    return candidate.enrolledAt().isAfter(current.enrolledAt());
  }

  private static int achievementRank(final AcademicEnrollmentStatus status) {
    if (status == AcademicEnrollmentStatus.PASSED || status == AcademicEnrollmentStatus.PROMOTED) {
      return 2;
    }

    return 1;
  }

  private record SpaceKey(UUID studyPlanId, UUID studyPlanSpaceId, @Nullable UUID instrumentId) {}
}
