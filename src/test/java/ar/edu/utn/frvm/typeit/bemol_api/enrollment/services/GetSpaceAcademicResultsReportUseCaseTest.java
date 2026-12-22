package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.AcademicLevelRepository;
import ar.edu.utn.frvm.typeit.bemol_api.academic.interfaces.StudyPlanRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.AccessScope;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceAcademicResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.SpaceAcademicResultsRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultRow;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GetSpaceAcademicResultsReportUseCaseTest {

  private static final UUID INSTITUTION_ID = UUID.randomUUID();
  private static final UUID YEAR_ID = UUID.randomUUID();
  private static final UUID T1_ID = UUID.randomUUID();
  private static final UUID T2_ID = UUID.randomUUID();
  private static final UUID P1_ID = UUID.randomUUID();
  private static final UUID P2_ID = UUID.randomUUID();
  private static final UUID LEVEL_1_ID = UUID.randomUUID();
  private static final UUID LEVEL_2_ID = UUID.randomUUID();
  private static final UUID SPACE_X_L1_ID = UUID.randomUUID();
  private static final UUID SPACE_X_L2_ID = UUID.randomUUID();

  @Mock private SpaceAcademicResultsRepository resultsRepository;
  @Mock private StudyPlanRepository studyPlans;
  @Mock private AcademicLevelRepository academicLevels;
  @Mock private ScopedAuthorizationService authorization;

  private GetSpaceAcademicResultsReportUseCase useCase;

  @BeforeEach
  void setUp() {
    useCase =
        new GetSpaceAcademicResultsReportUseCase(
            resultsRepository, studyPlans, academicLevels, authorization);
  }

  @Test
  void deduplicatesRepeatedAttemptsAndDistinguishesHomonymousSpaces() {
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.institution());

    final UUID e1 = UUID.randomUUID();
    final UUID e2 = UUID.randomUUID();
    final UUID e3 = UUID.randomUUID();
    final UUID e6 = UUID.randomUUID();

    final var rows =
        List.of(
            row(
                SPACE_X_L1_ID,
                "Espacio X",
                T1_ID,
                "T1",
                P1_ID,
                "Plan P1",
                LEVEL_1_ID,
                "Nivel 1",
                1,
                e1,
                "Ana",
                "Alvarez",
                "10000001",
                AcademicEnrollmentStatus.PASSED,
                2026,
                Instant.parse("2026-07-01T12:00:00Z")),
            row(
                SPACE_X_L1_ID,
                "Espacio X",
                T1_ID,
                "T1",
                P1_ID,
                "Plan P1",
                LEVEL_1_ID,
                "Nivel 1",
                1,
                e1,
                "Ana",
                "Alvarez",
                "10000001",
                AcademicEnrollmentStatus.PASSED,
                2026,
                Instant.parse("2026-11-20T12:00:00Z")),
            row(
                SPACE_X_L1_ID,
                "Espacio X",
                T1_ID,
                "T1",
                P1_ID,
                "Plan P1",
                LEVEL_1_ID,
                "Nivel 1",
                1,
                e2,
                "Bruno",
                "Benitez",
                "10000002",
                AcademicEnrollmentStatus.PROMOTED,
                2026,
                Instant.parse("2026-11-25T12:00:00Z")),
            row(
                SPACE_X_L1_ID,
                "Espacio X",
                T1_ID,
                "T1",
                P1_ID,
                "Plan P1",
                LEVEL_1_ID,
                "Nivel 1",
                1,
                e3,
                "Carla",
                "Castro",
                "10000003",
                AcademicEnrollmentStatus.REGULARIZED,
                2026,
                Instant.parse("2026-11-28T12:00:00Z")),
            row(
                SPACE_X_L2_ID,
                "Espacio X",
                T1_ID,
                "T1",
                P1_ID,
                "Plan P1",
                LEVEL_2_ID,
                "Nivel 2",
                2,
                e6,
                "Diego",
                "Diaz",
                "10000006",
                AcademicEnrollmentStatus.PASSED,
                2026,
                Instant.parse("2026-11-30T12:00:00Z")));

    when(resultsRepository.findValidResults(
            eq(INSTITUTION_ID),
            eq(YEAR_ID),
            eq(T1_ID),
            eq(null),
            eq(null),
            eq(null),
            eq(true),
            any()))
        .thenReturn(rows);

    final var response = useCase.execute(INSTITUTION_ID, YEAR_ID, T1_ID, null, null);

    assertThat(response.approvedTotal()).isEqualTo(3);
    assertThat(response.regularizedTotal()).isEqualTo(1);
    assertThat(response.spaces())
        .extracting(
            s -> s.studyPlanSpaceId(),
            s -> s.academicSpaceName(),
            s -> s.academicLevelName(),
            s -> s.approvedCount(),
            s -> s.regularizedCount())
        .containsExactly(
            tuple(SPACE_X_L1_ID, "Espacio X", "Nivel 1", 2, 1),
            tuple(SPACE_X_L2_ID, "Espacio X", "Nivel 2", 1, 0));

    final var approvedDetail =
        SpaceAcademicResultsAggregator.buildDetailStudents(
            rows.subList(0, 4), SpaceAcademicResultCategory.APPROVED);
    assertThat(approvedDetail.approvedCount()).isEqualTo(2);
    assertThat(approvedDetail.regularizedCount()).isEqualTo(1);
    assertThat(approvedDetail.students())
        .extracting(s -> s.studentId(), s -> s.academicStatus())
        .containsExactly(
            tuple(e1, AcademicEnrollmentStatus.PASSED),
            tuple(e2, AcademicEnrollmentStatus.PROMOTED));
  }

  @Test
  void returnsEmptyReportWhenCallerHasNoScopeOrRequestsUnauthorizedTrainingPath() {
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.none());

    final var noScope = useCase.execute(INSTITUTION_ID, YEAR_ID, null, null, null);
    assertThat(noScope.approvedTotal()).isZero();
    assertThat(noScope.regularizedTotal()).isZero();
    assertThat(noScope.spaces()).isEmpty();

    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of(T1_ID)));

    final var forbiddenPath = useCase.execute(INSTITUTION_ID, YEAR_ID, T2_ID, P2_ID, null);
    assertThat(forbiddenPath.approvedTotal()).isZero();
    assertThat(forbiddenPath.spaces()).isEmpty();
    verifyNoInteractions(resultsRepository);
  }

  private static SpaceAcademicResultRow row(
      final UUID studyPlanSpaceId,
      final String spaceName,
      final UUID trainingPathId,
      final String trainingPathName,
      final UUID studyPlanId,
      final String studyPlanName,
      final UUID levelId,
      final String levelName,
      final int levelOrder,
      final UUID studentId,
      final String firstName,
      final String lastName,
      final String documentNumber,
      final AcademicEnrollmentStatus status,
      final int year,
      final Instant completedAt) {
    return new SpaceAcademicResultRow(
        studyPlanSpaceId,
        spaceName,
        1,
        trainingPathId,
        trainingPathName,
        studyPlanId,
        studyPlanName,
        1,
        levelId,
        levelName,
        levelOrder,
        studentId,
        firstName,
        lastName,
        documentNumber,
        "LEG-" + documentNumber,
        status,
        year,
        completedAt,
        completedAt.minusSeconds(3600));
  }
}
