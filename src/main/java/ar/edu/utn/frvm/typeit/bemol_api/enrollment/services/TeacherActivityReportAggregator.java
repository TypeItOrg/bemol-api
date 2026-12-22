package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivityClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivityScheduleResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivityStudentResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherActivitySummaryResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherAssignedClassRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherClassEnrollmentRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

final class TeacherActivityReportAggregator {

  private static final Comparator<TeacherAssignedClassRow> CLASS_ORDER =
      Comparator.comparing(
              (TeacherAssignedClassRow row) -> row.trainingPathName(),
              String.CASE_INSENSITIVE_ORDER)
          .thenComparing(row -> row.academicSpaceName(), String.CASE_INSENSITIVE_ORDER)
          .thenComparing(
              row -> row.academicLevelOrder(), Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparingInt(row -> row.classNumber())
          .thenComparing(row -> row.courseClassId());

  private static final Comparator<TeacherClassEnrollmentRow> STUDENT_ORDER =
      Comparator.comparing(
              (TeacherClassEnrollmentRow row) -> row.studentLastName(),
              String.CASE_INSENSITIVE_ORDER)
          .thenComparing(row -> row.studentFirstName(), String.CASE_INSENSITIVE_ORDER)
          .thenComparing(row -> row.documentNumber())
          .thenComparing(row -> row.studentId());

  private static final Comparator<TeacherBucket> SUMMARY_ORDER =
      Comparator.comparingInt((TeacherBucket bucket) -> bucket.uniqueStudentCount())
          .reversed()
          .thenComparing(
              bucket -> bucket.representative.teacherLastName(), String.CASE_INSENSITIVE_ORDER)
          .thenComparing(
              bucket -> bucket.representative.teacherFirstName(), String.CASE_INSENSITIVE_ORDER)
          .thenComparing(bucket -> bucket.representative.teacherId());

  private TeacherActivityReportAggregator() {}

  static List<TeacherActivitySummaryResponse> summarizeTeachers(
      final List<TeacherAssignedClassRow> assignedClasses,
      final List<TeacherClassEnrollmentRow> enrollments) {
    final Map<UUID, Set<UUID>> studentsByClass = new HashMap<>();
    for (final var enrollment : enrollments) {
      studentsByClass
          .computeIfAbsent(enrollment.courseClassId(), ignored -> new HashSet<>())
          .add(enrollment.studentId());
    }

    final Map<UUID, TeacherBucket> buckets = new LinkedHashMap<>();
    for (final var assigned : assignedClasses) {
      final var bucket =
          buckets.computeIfAbsent(assigned.teacherId(), ignored -> new TeacherBucket(assigned));
      bucket.add(assigned, studentsByClass.getOrDefault(assigned.courseClassId(), Set.of()));
    }

    return buckets.values().stream()
        .sorted(SUMMARY_ORDER)
        .map(bucket -> bucket.toSummary())
        .toList();
  }

  static DetailResult buildDetail(
      final List<TeacherAssignedClassRow> assignedClasses,
      final List<TeacherClassEnrollmentRow> enrollments,
      final Map<UUID, List<TeacherActivityScheduleResponse>> schedulesByClassId,
      final Map<UUID, List<String>> sharedTeachersByClassId) {
    final Map<UUID, List<TeacherClassEnrollmentRow>> enrollmentsByClass = new HashMap<>();
    for (final var enrollment : enrollments) {
      enrollmentsByClass
          .computeIfAbsent(enrollment.courseClassId(), ignored -> new ArrayList<>())
          .add(enrollment);
    }

    final Map<UUID, TeacherAssignedClassRow> uniqueClasses = new LinkedHashMap<>();
    for (final var assigned : assignedClasses) {
      uniqueClasses.putIfAbsent(assigned.courseClassId(), assigned);
    }

    final Set<UUID> uniqueCourses = new HashSet<>();
    final Set<UUID> uniqueStudents = new HashSet<>();
    final List<TeacherActivityClassResponse> classes = new ArrayList<>();

    for (final var assigned : uniqueClasses.values().stream().sorted(CLASS_ORDER).toList()) {
      uniqueCourses.add(assigned.courseId());
      final var classStudents =
          deduplicateStudents(enrollmentsByClass.getOrDefault(assigned.courseClassId(), List.of()));
      for (final var student : classStudents) {
        uniqueStudents.add(student.studentId());
      }

      classes.add(
          new TeacherActivityClassResponse(
              assigned.courseClassId(),
              assigned.courseId(),
              assigned.classLabel(),
              assigned.academicSpaceName(),
              assigned.trainingPathId(),
              assigned.trainingPathName(),
              assigned.studyPlanName(),
              assigned.studyPlanVersion(),
              assigned.academicLevelName(),
              assigned.instrumentName(),
              assigned.academicYear(),
              sharedTeachersByClassId.getOrDefault(assigned.courseClassId(), List.of()),
              schedulesByClassId.getOrDefault(assigned.courseClassId(), List.of()),
              classStudents.size(),
              classStudents));
    }

    return new DetailResult(uniqueCourses.size(), uniqueStudents.size(), classes);
  }

  private static List<TeacherActivityStudentResponse> deduplicateStudents(
      final List<TeacherClassEnrollmentRow> rows) {
    final Map<UUID, TeacherClassEnrollmentRow> byStudent = new LinkedHashMap<>();
    for (final var row : rows.stream().sorted(STUDENT_ORDER).toList()) {
      byStudent.putIfAbsent(row.studentId(), row);
    }
    return byStudent.values().stream().map(row -> row.toStudentResponse()).toList();
  }

  record DetailResult(
      int courseCount, int uniqueStudentCount, List<TeacherActivityClassResponse> classes) {}

  private static final class TeacherBucket {
    private final TeacherAssignedClassRow representative;
    private final Set<UUID> classIds = new HashSet<>();
    private final Set<UUID> courseIds = new HashSet<>();
    private final Set<UUID> studentIds = new HashSet<>();
    private final Set<String> trainingPathNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    private TeacherBucket(final TeacherAssignedClassRow representative) {
      this.representative = representative;
    }

    private void add(final TeacherAssignedClassRow assigned, final Set<UUID> classStudentIds) {
      classIds.add(assigned.courseClassId());
      courseIds.add(assigned.courseId());
      trainingPathNames.add(assigned.trainingPathName());
      studentIds.addAll(classStudentIds);
    }

    private int uniqueStudentCount() {
      return studentIds.size();
    }

    private TeacherActivitySummaryResponse toSummary() {
      return new TeacherActivitySummaryResponse(
          representative.teacherId(),
          representative.teacherDisplayName(),
          representative.teacherDocumentNumber(),
          classIds.size(),
          courseIds.size(),
          studentIds.size(),
          List.copyOf(trainingPathNames));
    }
  }
}
