package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.AccessScope;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.StudentAcademicTrajectoryRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentAcademicTrajectoryRow;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Student;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.PersonNotFoundException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.StudentRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GetStudentAcademicTrajectoryReportUseCaseTest {
  private StudentRepository students;
  private StudentAcademicTrajectoryRepository trajectoryRepository;
  private ScopedAuthorizationService authorization;
  private GetStudentAcademicTrajectoryReportUseCase useCase;

  private UUID institutionId;
  private UUID studentId;

  @BeforeEach
  void setUp() {
    students = mock(StudentRepository.class);
    trajectoryRepository = mock(StudentAcademicTrajectoryRepository.class);
    authorization = mock(ScopedAuthorizationService.class);
    useCase =
        new GetStudentAcademicTrajectoryReportUseCase(
            students, trajectoryRepository, authorization);

    institutionId = UUID.randomUUID();
    studentId = UUID.randomUUID();
  }

  @Test
  void deduplicatesRetakesKeepingHighestValidAchievementAndDistinctInstruments() {
    final UUID planId = UUID.randomUUID();
    final UUID cavPlanId = UUID.randomUUID();
    final UUID pathId = UUID.randomUUID();
    final UUID cavPathId = UUID.randomUUID();
    final UUID audioSpaceId = UUID.randomUUID();
    final UUID instrumentSpaceId = UUID.randomUUID();
    final UUID historySpaceId = UUID.randomUUID();
    final UUID pianoId = UUID.randomUUID();
    final UUID guitarId = UUID.randomUUID();

    mockStudent("Ana", "Gomez", "33111222", "LEG-10");
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.institution());
    when(trajectoryRepository.findValidAchievements(
            institutionId, studentId, true, Set.of(new UUID(0, 0))))
        .thenReturn(
            List.of(
                row(
                    planId,
                    "Plan Prof",
                    1,
                    pathId,
                    "Profesorado",
                    audioSpaceId,
                    "Audioperceptiva I",
                    "Nivel 1",
                    1,
                    1,
                    null,
                    null,
                    AcademicEnrollmentStatus.REGULARIZED,
                    2024,
                    Instant.parse("2024-12-01T00:00:00Z")),
                row(
                    planId,
                    "Plan Prof",
                    1,
                    pathId,
                    "Profesorado",
                    audioSpaceId,
                    "Audioperceptiva I",
                    "Nivel 1",
                    1,
                    1,
                    null,
                    null,
                    AcademicEnrollmentStatus.PASSED,
                    2025,
                    Instant.parse("2025-12-01T00:00:00Z")),
                row(
                    planId,
                    "Plan Prof",
                    1,
                    pathId,
                    "Profesorado",
                    instrumentSpaceId,
                    "Instrumento I",
                    "Nivel 1",
                    1,
                    2,
                    pianoId,
                    "Piano",
                    AcademicEnrollmentStatus.REGULARIZED,
                    2024,
                    Instant.parse("2024-12-01T00:00:00Z")),
                row(
                    planId,
                    "Plan Prof",
                    1,
                    pathId,
                    "Profesorado",
                    instrumentSpaceId,
                    "Instrumento I",
                    "Nivel 1",
                    1,
                    2,
                    pianoId,
                    "Piano",
                    AcademicEnrollmentStatus.REGULARIZED,
                    2026,
                    Instant.parse("2026-12-01T00:00:00Z")),
                row(
                    planId,
                    "Plan Prof",
                    1,
                    pathId,
                    "Profesorado",
                    instrumentSpaceId,
                    "Instrumento I",
                    "Nivel 1",
                    1,
                    2,
                    guitarId,
                    "Guitarra",
                    AcademicEnrollmentStatus.PROMOTED,
                    2025,
                    Instant.parse("2025-12-01T00:00:00Z")),
                row(
                    cavPlanId,
                    "Plan CAV",
                    1,
                    cavPathId,
                    "CAV",
                    historySpaceId,
                    "Lenguaje Musical",
                    "Nivel 1",
                    1,
                    1,
                    null,
                    null,
                    AcademicEnrollmentStatus.PROMOTED,
                    2025,
                    Instant.parse("2025-11-20T00:00:00Z"))));

    final var response = useCase.execute(institutionId, studentId);

    assertThat(response.studentName()).isEqualTo("Ana Gomez");
    assertThat(response.documentNumber()).isEqualTo("33111222");
    assertThat(response.totalCount()).isEqualTo(4);
    assertThat(response.passedCount()).isEqualTo(1);
    assertThat(response.promotedCount()).isEqualTo(2);
    assertThat(response.regularizedCount()).isEqualTo(1);
    assertThat(response.items())
        .extracting(
            item -> item.trainingPathName(),
            item -> item.academicSpaceName(),
            item -> item.instrumentName(),
            item -> item.academicStatus(),
            item -> item.academicYear())
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "CAV", "Lenguaje Musical", null, AcademicEnrollmentStatus.PROMOTED, 2025),
            org.assertj.core.groups.Tuple.tuple(
                "Profesorado", "Audioperceptiva I", null, AcademicEnrollmentStatus.PASSED, 2025),
            org.assertj.core.groups.Tuple.tuple(
                "Profesorado",
                "Instrumento I",
                "Guitarra",
                AcademicEnrollmentStatus.PROMOTED,
                2025),
            org.assertj.core.groups.Tuple.tuple(
                "Profesorado",
                "Instrumento I",
                "Piano",
                AcademicEnrollmentStatus.REGULARIZED,
                2026));
  }

  @Test
  void returnsEmptyTrajectoryWhenUserHasNoAccessiblePaths() {
    mockStudent("Ana", "Gomez", "33111222", null);
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of()));

    final var response = useCase.execute(institutionId, studentId);

    assertThat(response.totalCount()).isZero();
    assertThat(response.items()).isEmpty();
    verifyNoInteractions(trajectoryRepository);
  }

  @Test
  void throwsNotFoundWhenStudentDoesNotBelongToInstitution() {
    when(students.findByIdAndInstitution_Id(studentId, institutionId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> useCase.execute(institutionId, studentId))
        .isInstanceOf(PersonNotFoundException.class);
  }

  private void mockStudent(
      final String firstName,
      final String lastName,
      final String documentNumber,
      final @Nullable String fileNumber) {
    final var person = mock(Person.class);
    when(person.getFirstName()).thenReturn(firstName);
    when(person.getLastName()).thenReturn(lastName);
    when(person.getDocumentNumber()).thenReturn(documentNumber);

    final var student = mock(Student.class);
    when(student.getId()).thenReturn(studentId);
    when(student.getPerson()).thenReturn(person);
    if (fileNumber != null) {
      when(student.getFileNumber()).thenReturn(fileNumber);
    }

    when(students.findByIdAndInstitution_Id(studentId, institutionId))
        .thenReturn(Optional.of(student));
  }

  private static StudentAcademicTrajectoryRow row(
      final UUID planId,
      final String planName,
      final int planVersion,
      final UUID pathId,
      final String pathName,
      final UUID spaceId,
      final String spaceName,
      final @Nullable String levelName,
      final @Nullable Integer levelOrder,
      final int spaceOrder,
      final @Nullable UUID instrumentId,
      final @Nullable String instrumentName,
      final AcademicEnrollmentStatus status,
      final int year,
      final Instant completedAt) {
    return new StudentAcademicTrajectoryRow(
        planId,
        planName,
        planVersion,
        pathId,
        pathName,
        spaceId,
        spaceName,
        levelName,
        levelOrder,
        spaceOrder,
        instrumentId,
        instrumentName,
        status,
        year,
        completedAt,
        completedAt.minusSeconds(3600));
  }
}
