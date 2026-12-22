package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilityClassResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilityStudentResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilitySummaryResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentClassEnrollmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentCourseClassRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentOptionRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.InstrumentAvailabilityScheduleLoader.ClassAvailability;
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
import org.jspecify.annotations.Nullable;

final class InstrumentAvailabilityAggregator {

  private static final Comparator<InstrumentCourseClassRow> CLASS_ORDER =
      Comparator.comparing(
              (InstrumentCourseClassRow row) -> row.trainingPathName(),
              String.CASE_INSENSITIVE_ORDER)
          .thenComparing(row -> row.academicSpaceName(), String.CASE_INSENSITIVE_ORDER)
          .thenComparing(
              row -> row.academicLevelOrder(), Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparingInt(row -> row.classNumber())
          .thenComparing(row -> row.courseClassId());

  private static final Comparator<InstrumentClassEnrollmentRow> STUDENT_ORDER =
      Comparator.comparing(
              (InstrumentClassEnrollmentRow row) -> row.studentLastName(),
              String.CASE_INSENSITIVE_ORDER)
          .thenComparing(row -> row.studentFirstName(), String.CASE_INSENSITIVE_ORDER)
          .thenComparing(row -> row.documentNumber())
          .thenComparing(row -> row.studentId());

  private static final Comparator<InstrumentBucket> SUMMARY_ORDER =
      Comparator.comparingInt((InstrumentBucket bucket) -> bucket.uniqueStudentCount())
          .reversed()
          .thenComparing(bucket -> bucket.instrumentName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(bucket -> bucket.instrumentId);

  private InstrumentAvailabilityAggregator() {}

  static SummaryResult summarizeInstruments(
      final List<InstrumentOptionRow> instruments,
      final List<InstrumentCourseClassRow> classes,
      final List<InstrumentClassEnrollmentRow> enrollments,
      final Map<UUID, ClassAvailability> availabilityByClassId) {
    final Map<UUID, Set<UUID>> studentsByClass = new HashMap<>();
    for (final var enrollment : enrollments) {
      studentsByClass
          .computeIfAbsent(enrollment.courseClassId(), ignored -> new HashSet<>())
          .add(enrollment.studentId());
    }

    final Map<UUID, InstrumentBucket> buckets = new LinkedHashMap<>();
    for (final var instrument : instruments) {
      if (instrument.active()) {
        buckets.put(
            instrument.instrumentId(),
            new InstrumentBucket(instrument.instrumentId(), instrument.instrumentName()));
      }
    }

    final Set<UUID> allUniqueStudents = new HashSet<>();
    for (final var item : classes) {
      final var bucket =
          buckets.computeIfAbsent(
              item.instrumentId(),
              ignored -> new InstrumentBucket(item.instrumentId(), item.instrumentName()));
      final var classStudents = studentsByClass.getOrDefault(item.courseClassId(), Set.of());
      allUniqueStudents.addAll(classStudents);
      bucket.add(
          item,
          classStudents,
          availabilityByClassId.getOrDefault(item.courseClassId(), ClassAvailability.EMPTY));
    }

    final var summaries =
        buckets.values().stream().sorted(SUMMARY_ORDER).map(bucket -> bucket.toSummary()).toList();

    return new SummaryResult(allUniqueStudents.size(), summaries);
  }

  static DetailResult buildDetail(
      final List<InstrumentCourseClassRow> classes,
      final List<InstrumentClassEnrollmentRow> enrollments,
      final Map<UUID, ClassAvailability> availabilityByClassId,
      final Map<UUID, List<String>> teachersByClassId) {
    final Map<UUID, List<InstrumentClassEnrollmentRow>> enrollmentsByClass = new HashMap<>();
    for (final var enrollment : enrollments) {
      enrollmentsByClass
          .computeIfAbsent(enrollment.courseClassId(), ignored -> new ArrayList<>())
          .add(enrollment);
    }

    final Map<UUID, InstrumentCourseClassRow> uniqueClasses = new LinkedHashMap<>();
    for (final var item : classes) {
      uniqueClasses.putIfAbsent(item.courseClassId(), item);
    }

    final Set<UUID> uniqueCourses = new HashSet<>();
    final Set<UUID> uniqueStudents = new HashSet<>();
    final List<InstrumentAvailabilityClassResponse> classResponses = new ArrayList<>();
    int totalCapacity = 0;
    boolean hasCapacity = false;
    int occupiedCapacity = 0;

    for (final var item : uniqueClasses.values().stream().sorted(CLASS_ORDER).toList()) {
      uniqueCourses.add(item.courseId());
      final var classStudents =
          deduplicateStudents(enrollmentsByClass.getOrDefault(item.courseClassId(), List.of()));
      for (final var student : classStudents) {
        uniqueStudents.add(student.studentId());
      }

      final var availability =
          availabilityByClassId.getOrDefault(item.courseClassId(), ClassAvailability.EMPTY);
      final Integer classTotal = availability.totalCapacity();
      if (classTotal != null) {
        hasCapacity = true;
        totalCapacity += classTotal;
      }
      occupiedCapacity += availability.occupiedCapacity();

      classResponses.add(
          new InstrumentAvailabilityClassResponse(
              item.courseClassId(),
              item.courseId(),
              item.classLabel(),
              item.academicSpaceName(),
              item.format(),
              item.trainingPathId(),
              item.trainingPathName(),
              item.studyPlanName(),
              item.studyPlanVersion(),
              item.academicLevelName(),
              teachersByClassId.getOrDefault(item.courseClassId(), List.of()),
              availability.totalCapacity(),
              availability.occupiedCapacity(),
              availability.remainingCapacity(),
              availability.slots(),
              classStudents.size(),
              classStudents));
    }

    final Integer finalTotal = hasCapacity ? totalCapacity : null;
    final Integer finalRemaining =
        finalTotal == null ? null : Math.max(0, finalTotal - occupiedCapacity);

    return new DetailResult(
        uniqueCourses.size(),
        uniqueStudents.size(),
        finalTotal,
        occupiedCapacity,
        finalRemaining,
        classResponses);
  }

  private static List<InstrumentAvailabilityStudentResponse> deduplicateStudents(
      final List<InstrumentClassEnrollmentRow> rows) {
    final Map<UUID, InstrumentClassEnrollmentRow> byStudent = new LinkedHashMap<>();
    for (final var row : rows.stream().sorted(STUDENT_ORDER).toList()) {
      byStudent.putIfAbsent(row.studentId(), row);
    }
    return byStudent.values().stream().map(row -> row.toStudentResponse()).toList();
  }

  record SummaryResult(
      int totalUniqueStudents, List<InstrumentAvailabilitySummaryResponse> instruments) {}

  record DetailResult(
      int courseCount,
      int uniqueStudentCount,
      @Nullable Integer totalCapacity,
      int occupiedCapacity,
      @Nullable Integer remainingCapacity,
      List<InstrumentAvailabilityClassResponse> classes) {}

  private static final class InstrumentBucket {
    private final UUID instrumentId;
    private final String instrumentName;
    private final Set<UUID> classIds = new HashSet<>();
    private final Set<UUID> courseIds = new HashSet<>();
    private final Set<UUID> studentIds = new HashSet<>();
    private final Set<String> trainingPathNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private int totalCapacity;
    private boolean hasCapacity;
    private int occupiedCapacity;

    private InstrumentBucket(final UUID instrumentId, final String instrumentName) {
      this.instrumentId = instrumentId;
      this.instrumentName = instrumentName;
    }

    private void add(
        final InstrumentCourseClassRow item,
        final Set<UUID> classStudents,
        final ClassAvailability availability) {
      if (classIds.add(item.courseClassId())) {
        final Integer classTotal = availability.totalCapacity();
        if (classTotal != null) {
          hasCapacity = true;
          totalCapacity += classTotal;
        }
        occupiedCapacity += availability.occupiedCapacity();
      }
      courseIds.add(item.courseId());
      trainingPathNames.add(item.trainingPathName());
      studentIds.addAll(classStudents);
    }

    private int uniqueStudentCount() {
      return studentIds.size();
    }

    private InstrumentAvailabilitySummaryResponse toSummary() {
      final Integer finalTotal = hasCapacity ? totalCapacity : null;
      final Integer finalRemaining =
          finalTotal == null ? null : Math.max(0, finalTotal - occupiedCapacity);
      return new InstrumentAvailabilitySummaryResponse(
          instrumentId,
          instrumentName,
          classIds.size(),
          courseIds.size(),
          studentIds.size(),
          finalTotal,
          occupiedCapacity,
          finalRemaining,
          List.copyOf(trainingPathNames));
    }
  }
}
