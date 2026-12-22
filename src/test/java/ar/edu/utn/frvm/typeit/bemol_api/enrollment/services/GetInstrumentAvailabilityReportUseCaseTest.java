package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.AcademicSpaceFormat;
import ar.edu.utn.frvm.typeit.bemol_api.academic.enums.CourseDay;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.AccessScope;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.InstrumentAvailabilityReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilitySlotResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentClassEnrollmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentCourseClassRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentOptionRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.InstrumentAvailabilityScheduleLoader.ClassAvailability;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetInstrumentAvailabilityReportUseCaseTest {

  private static final UUID INSTITUTION_ID = UUID.randomUUID();
  private static final UUID YEAR_2026_ID = UUID.randomUUID();
  private static final UUID T1_ID = UUID.randomUUID();
  private static final UUID T2_ID = UUID.randomUUID();
  private static final UUID PIANO_ID = UUID.randomUUID();
  private static final UUID VIOLIN_ID = UUID.randomUUID();
  private static final UUID FLAUTA_ID = UUID.randomUUID();

  @Mock private AcademicYearRepository academicYears;
  @Mock private InstrumentAvailabilityReportRepository reportRepository;
  @Mock private InstrumentAvailabilityScheduleLoader scheduleLoader;
  @Mock private ScopedAuthorizationService authorization;
  @Mock private AcademicYear year2026;

  private GetInstrumentAvailabilityReportUseCase useCase;

  @BeforeEach
  void setUp() {
    useCase =
        new GetInstrumentAvailabilityReportUseCase(
            academicYears, reportRepository, scheduleLoader, authorization);
    when(year2026.getYear()).thenReturn(2026);
    when(academicYears.findByIdAndInstitution_Id(YEAR_2026_ID, INSTITUTION_ID))
        .thenReturn(Optional.of(year2026));
  }

  @Test
  void deduplicatesStudentsPerInstrumentIncludesZeroInstrumentAndAggregatesCapacity() {
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.institution());

    final UUID pianoClass1 = UUID.randomUUID();
    final UUID pianoClass2 = UUID.randomUUID();
    final UUID violinClass1 = UUID.randomUUID();

    final var instruments =
        List.of(
            new InstrumentOptionRow(FLAUTA_ID, "Flauta", true),
            new InstrumentOptionRow(PIANO_ID, "Piano", true),
            new InstrumentOptionRow(VIOLIN_ID, "Violín", true));
    final var classes =
        List.of(
            classRow(PIANO_ID, "Piano", pianoClass1, 1, "Instrumento I"),
            classRow(PIANO_ID, "Piano", pianoClass2, 1, "Repertorio de Piano"),
            classRow(VIOLIN_ID, "Violín", violinClass1, 1, "Instrumento I"));

    final UUID e1 = UUID.randomUUID();
    final UUID e2 = UUID.randomUUID();
    final UUID e6 = UUID.randomUUID();

    final var enrollments =
        List.of(
            enrollment(pianoClass1, e1, "Ana", "Alvarez", "30000001"),
            enrollment(pianoClass2, e1, "Ana", "Alvarez", "30000001"),
            enrollment(pianoClass1, e2, "Bruno", "Benitez", "30000002"),
            enrollment(violinClass1, e6, "Elena", "Esteban", "30000006"));

    final var slot1 =
        new InstrumentAvailabilitySlotResponse(
            CourseDay.MONDAY,
            LocalTime.of(14, 0),
            LocalTime.of(15, 0),
            true,
            1,
            1,
            0,
            "Alvarez, Ana");
    final var slot2 =
        new InstrumentAvailabilitySlotResponse(
            CourseDay.MONDAY, LocalTime.of(15, 0), LocalTime.of(16, 0), false, 0, 1, 1, null);

    when(reportRepository.findInstruments(INSTITUTION_ID, null)).thenReturn(instruments);
    when(reportRepository.findInstrumentClasses(
            eq(INSTITUTION_ID), eq(YEAR_2026_ID), eq(T1_ID), eq(null), eq(true), any()))
        .thenReturn(classes);
    when(reportRepository.findClassEnrollments(
            eq(INSTITUTION_ID), eq(Set.of(pianoClass1, pianoClass2, violinClass1))))
        .thenReturn(enrollments);
    when(scheduleLoader.loadByClassId(INSTITUTION_ID, classes))
        .thenReturn(
            Map.of(
                pianoClass1, new ClassAvailability(2, 1, 1, List.of(slot1, slot2)),
                pianoClass2, new ClassAvailability(2, 1, 1, List.of(slot1, slot2)),
                violinClass1, new ClassAvailability(1, 1, 0, List.of(slot1))));

    final var report = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, T1_ID, null);

    assertThat(report.academicYear()).isEqualTo(2026);
    assertThat(report.instrumentCount()).isEqualTo(3);
    assertThat(report.totalUniqueStudents()).isEqualTo(3);
    assertThat(report.instruments())
        .extracting(
            i -> i.instrumentName(),
            i -> i.uniqueStudentCount(),
            i -> i.totalCapacity(),
            i -> i.occupiedCapacity(),
            i -> i.remainingCapacity())
        .containsExactly(
            tuple("Piano", 2, 4, 2, 2),
            tuple("Violín", 1, 1, 1, 0),
            tuple("Flauta", 0, null, 0, null));
  }

  @Test
  void returnsEmptyReportWithoutScopeOrForUnauthorizedTrainingPath() {
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.none());

    final var noScope = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, null, null);
    assertThat(noScope.instruments()).isEmpty();
    assertThat(noScope.instrumentCount()).isZero();

    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of(T1_ID)));

    final var forbiddenPath = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, T2_ID, null);
    assertThat(forbiddenPath.instruments()).isEmpty();
    verifyNoInteractions(reportRepository, scheduleLoader);
  }

  private static InstrumentCourseClassRow classRow(
      final UUID instrumentId,
      final String instrumentName,
      final UUID classId,
      final int classNumber,
      final String spaceName) {
    return new InstrumentCourseClassRow(
        instrumentId,
        instrumentName,
        classId,
        classNumber,
        UUID.randomUUID(),
        spaceName,
        AcademicSpaceFormat.INDIVIDUAL,
        T1_ID,
        "Profesorado",
        "Plan Profesorado",
        1,
        "Nivel 1",
        1);
  }

  private static InstrumentClassEnrollmentRow enrollment(
      final UUID classId,
      final UUID studentId,
      final String firstName,
      final String lastName,
      final String dni) {
    return new InstrumentClassEnrollmentRow(
        classId,
        UUID.randomUUID(),
        studentId,
        firstName,
        lastName,
        dni,
        "LEG-" + dni,
        CourseEnrollmentStatus.ENROLLED,
        AcademicEnrollmentStatus.IN_PROGRESS);
  }
}
