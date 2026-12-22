package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceAcademicResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultStudentResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultSummaryResponse;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class SpaceAcademicResultsAggregator {
  private static final Comparator<SpaceAcademicResultRow> SPACE_ORDER =
      Comparator.comparing(SpaceAcademicResultRow::trainingPathName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(SpaceAcademicResultRow::studyPlanName, String.CASE_INSENSITIVE_ORDER)
          .thenComparingInt(SpaceAcademicResultRow::studyPlanVersion)
          .thenComparing(
              SpaceAcademicResultRow::academicLevelOrder,
              Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparingInt(SpaceAcademicResultRow::spaceDisplayOrder)
          .thenComparing(SpaceAcademicResultRow::academicSpaceName, String.CASE_INSENSITIVE_ORDER);

  private static final Comparator<SpaceAcademicResultRow> STUDENT_ORDER =
      Comparator.comparing(SpaceAcademicResultRow::studentLastName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(SpaceAcademicResultRow::studentFirstName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(SpaceAcademicResultRow::documentNumber)
          .thenComparing(SpaceAcademicResultRow::studentId);

  private SpaceAcademicResultsAggregator() {}

  static List<SpaceAcademicResultSummaryResponse> summarizeSpaces(
      final List<SpaceAcademicResultRow> rows) {
    final Map<UUID, SpaceBucket> buckets = new LinkedHashMap<>();

    for (final var row : rows) {
      final var bucket =
          buckets.computeIfAbsent(row.studyPlanSpaceId(), ignored -> new SpaceBucket(row));
      bucket.add(row);
    }

    return buckets.values().stream()
        .sorted(Comparator.comparing(SpaceBucket::representative, SPACE_ORDER))
        .map(SpaceBucket::toSummary)
        .toList();
  }

  static SpaceDetailStudents buildDetailStudents(
      final List<SpaceAcademicResultRow> rows, final SpaceAcademicResultCategory category) {
    final Map<UUID, SpaceAcademicResultRow> approvedByStudent = new LinkedHashMap<>();
    final Map<UUID, SpaceAcademicResultRow> regularizedByStudent = new LinkedHashMap<>();

    for (final var row : rows) {
      if (isApproval(row.academicStatus())) {
        putIfMoreRecent(approvedByStudent, row);
      } else if (row.academicStatus() == AcademicEnrollmentStatus.REGULARIZED) {
        putIfMoreRecent(regularizedByStudent, row);
      }
    }

    final List<SpaceAcademicResultStudentResponse> students =
        switch (category) {
          case APPROVED -> sortedStudents(approvedByStudent);
          case REGULARIZED -> sortedStudents(regularizedByStudent);
          case ALL -> {
            final Map<UUID, SpaceAcademicResultRow> merged =
                new LinkedHashMap<>(regularizedByStudent);
            merged.putAll(approvedByStudent);
            yield sortedStudents(merged);
          }
        };

    return new SpaceDetailStudents(approvedByStudent.size(), regularizedByStudent.size(), students);
  }

  private static List<SpaceAcademicResultStudentResponse> sortedStudents(
      final Map<UUID, SpaceAcademicResultRow> byStudent) {
    return byStudent.values().stream()
        .sorted(STUDENT_ORDER)
        .map(SpaceAcademicResultRow::toStudentResponse)
        .toList();
  }

  private static void putIfMoreRecent(
      final Map<UUID, SpaceAcademicResultRow> byStudent, final SpaceAcademicResultRow candidate) {
    final var existing = byStudent.get(candidate.studentId());
    if (existing == null || isMoreRecent(candidate, existing)) {
      byStudent.put(candidate.studentId(), candidate);
    }
  }

  private static boolean isMoreRecent(
      final SpaceAcademicResultRow candidate, final SpaceAcademicResultRow current) {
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

  static boolean isApproval(final AcademicEnrollmentStatus status) {
    return status == AcademicEnrollmentStatus.PASSED || status == AcademicEnrollmentStatus.PROMOTED;
  }

  record SpaceDetailStudents(
      int approvedCount, int regularizedCount, List<SpaceAcademicResultStudentResponse> students) {}

  private static final class SpaceBucket {
    private final SpaceAcademicResultRow representative;
    private final Map<UUID, SpaceAcademicResultRow> approvedByStudent = new LinkedHashMap<>();
    private final Map<UUID, SpaceAcademicResultRow> regularizedByStudent = new LinkedHashMap<>();

    private SpaceBucket(final SpaceAcademicResultRow representative) {
      this.representative = representative;
    }

    private void add(final SpaceAcademicResultRow row) {
      if (isApproval(row.academicStatus())) {
        putIfMoreRecent(approvedByStudent, row);
      } else if (row.academicStatus() == AcademicEnrollmentStatus.REGULARIZED) {
        putIfMoreRecent(regularizedByStudent, row);
      }
    }

    private SpaceAcademicResultRow representative() {
      return representative;
    }

    private SpaceAcademicResultSummaryResponse toSummary() {
      return new SpaceAcademicResultSummaryResponse(
          representative.studyPlanSpaceId(),
          representative.academicSpaceName(),
          representative.trainingPathId(),
          representative.trainingPathName(),
          representative.studyPlanId(),
          representative.studyPlanName(),
          representative.studyPlanVersion(),
          representative.academicLevelId(),
          representative.academicLevelName(),
          approvedByStudent.size(),
          regularizedByStudent.size());
    }
  }
}
