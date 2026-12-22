package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.edu.utn.frvm.typeit.bemol_api.academic.entities.AcademicYear;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicYearRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.AccessScope;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.CourseEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.TeacherActivityReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherAssignedClassRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.TeacherClassEnrollmentRow;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetTeacherActivityReportUseCaseTest {

  private static final UUID INSTITUTION_ID = UUID.randomUUID();
  private static final UUID YEAR_2026_ID = UUID.randomUUID();
  private static final UUID PROFESORADO_ID = UUID.randomUUID();
  private static final UUID CAV_ID = UUID.randomUUID();
  private static final UUID D1_ID = UUID.randomUUID();
  private static final UUID D2_ID = UUID.randomUUID();
  private static final UUID D0_ID = UUID.randomUUID();
  private static final UUID CL1_ID = UUID.randomUUID();
  private static final UUID CL2_ID = UUID.randomUUID();
  private static final UUID CL0_ID = UUID.randomUUID();

  @Mock private AcademicYearRepository academicYears;
  @Mock private TeacherActivityReportRepository reportRepository;
  @Mock private ScopedAuthorizationService authorization;
  @Mock private AcademicYear year2026;

  private GetTeacherActivityReportUseCase useCase;

  @BeforeEach
  void setUp() {
    useCase = new GetTeacherActivityReportUseCase(academicYears, reportRepository, authorization);
    when(year2026.getYear()).thenReturn(2026);
    when(academicYears.findByIdAndInstitution_Id(YEAR_2026_ID, INSTITUTION_ID))
        .thenReturn(Optional.of(year2026));
  }

  @Test
  void deduplicatesUniqueStudentsHandlesSharedClassesAndIncludesZeroStudentTeachers() {
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.institution());

    final UUID course1 = UUID.randomUUID();
    final UUID course2 = UUID.randomUUID();
    final UUID course0 = UUID.randomUUID();

    final var assignedClasses =
        List.of(
            assigned(
                D1_ID,
                "Ana",
                "Acosta",
                "20000001",
                CL1_ID,
                1,
                course1,
                "Armonía",
                PROFESORADO_ID,
                "Profesorado"),
            assigned(
                D2_ID,
                "Bruno",
                "Baez",
                "20000002",
                CL1_ID,
                1,
                course1,
                "Armonía",
                PROFESORADO_ID,
                "Profesorado"),
            assigned(
                D1_ID,
                "Ana",
                "Acosta",
                "20000001",
                CL2_ID,
                2,
                course2,
                "Audioperceptiva",
                CAV_ID,
                "CAV"),
            assigned(
                D0_ID,
                "Carla",
                "Cano",
                "20000000",
                CL0_ID,
                1,
                course0,
                "Coro",
                PROFESORADO_ID,
                "Profesorado"));

    final UUID e1 = UUID.randomUUID();
    final UUID e2 = UUID.randomUUID();
    final UUID e3 = UUID.randomUUID();

    final var enrollments =
        List.of(
            enrollment(CL1_ID, e1, "Elena", "Echeverria", "30000001"),
            enrollment(CL1_ID, e2, "Facundo", "Farias", "30000002"),
            enrollment(CL2_ID, e1, "Elena", "Echeverria", "30000001"),
            enrollment(CL2_ID, e3, "Gala", "Gomez", "30000003"));

    when(reportRepository.findAssignedClasses(
            eq(INSTITUTION_ID), eq(YEAR_2026_ID), eq(null), eq(null), eq(true), any()))
        .thenReturn(assignedClasses);
    when(reportRepository.findClassEnrollments(
            eq(INSTITUTION_ID), eq(Set.of(CL1_ID, CL2_ID, CL0_ID))))
        .thenReturn(enrollments);

    final var report = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, null);

    assertThat(report.academicYear()).isEqualTo(2026);
    assertThat(report.teacherCount()).isEqualTo(3);
    assertThat(report.totalClasses()).isEqualTo(3);
    assertThat(report.teachers())
        .extracting(
            t -> t.teacherId(),
            t -> t.classCount(),
            t -> t.courseCount(),
            t -> t.uniqueStudentCount(),
            t -> t.trainingPathNames())
        .containsExactly(
            tuple(D1_ID, 2, 2, 3, List.of("CAV", "Profesorado")),
            tuple(D2_ID, 1, 1, 2, List.of("Profesorado")),
            tuple(D0_ID, 1, 1, 0, List.of("Profesorado")));
  }

  @Test
  void returnsEmptyReportWithoutScopeOrForUnauthorizedTrainingPath() {
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.none());

    final var empty = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, null);
    assertThat(empty.teachers()).isEmpty();
    assertThat(empty.teacherCount()).isZero();

    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of(PROFESORADO_ID)));

    final var outOfScope = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, CAV_ID);
    assertThat(outOfScope.teachers()).isEmpty();
    verifyNoInteractions(reportRepository);
  }

  private static TeacherAssignedClassRow assigned(
      final UUID teacherId,
      final String firstName,
      final String lastName,
      final String dni,
      final UUID classId,
      final int classNumber,
      final UUID courseId,
      final String spaceName,
      final UUID pathId,
      final String pathName) {
    return new TeacherAssignedClassRow(
        teacherId,
        firstName,
        lastName,
        dni,
        classId,
        classNumber,
        courseId,
        spaceName,
        pathId,
        pathName,
        "Plan " + pathName,
        1,
        "Nivel 1",
        1,
        null,
        2026);
  }

  private static TeacherClassEnrollmentRow enrollment(
      final UUID classId,
      final UUID studentId,
      final String firstName,
      final String lastName,
      final String dni) {
    return new TeacherClassEnrollmentRow(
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
