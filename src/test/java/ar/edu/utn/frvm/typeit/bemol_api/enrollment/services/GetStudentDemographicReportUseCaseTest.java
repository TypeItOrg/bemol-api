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
import ar.edu.utn.frvm.typeit.bemol_api.common.time.BusinessDateProvider;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EducationLevel;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.StudentDemographicReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PersonEducationFallbackRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicEnrollmentRow;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
import java.time.Instant;
import java.time.LocalDate;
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
class GetStudentDemographicReportUseCaseTest {

  private static final UUID INSTITUTION_ID = UUID.randomUUID();
  private static final UUID YEAR_2026_ID = UUID.randomUUID();
  private static final UUID T1_ID = UUID.randomUUID();
  private static final UUID T2_ID = UUID.randomUUID();
  private static final LocalDate REF_DATE = LocalDate.of(2026, 6, 30);

  @Mock private AcademicYearRepository academicYears;
  @Mock private StudentDemographicReportRepository reportRepository;
  @Mock private ScopedAuthorizationService authorization;
  @Mock private BusinessDateProvider businessDateProvider;
  @Mock private AcademicYear year2026;

  private GetStudentDemographicReportUseCase useCase;

  @BeforeEach
  void setUp() {
    useCase =
        new GetStudentDemographicReportUseCase(
            academicYears, reportRepository, authorization, businessDateProvider);
    when(year2026.getYear()).thenReturn(2026);
    when(academicYears.findByIdAndInstitution_Id(YEAR_2026_ID, INSTITUTION_ID))
        .thenReturn(Optional.of(year2026));
  }

  @Test
  void deduplicatesMultipleEnrollmentsComputesHighlightsAgeBucketsAndNotInformed() {
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.institution());

    final UUID s1 = UUID.randomUUID();
    final UUID p1 = UUID.randomUUID();
    final UUID s2 = UUID.randomUUID();
    final UUID p2 = UUID.randomUUID();
    final UUID s3 = UUID.randomUUID();
    final UUID p3 = UUID.randomUUID();
    final UUID level1 = UUID.randomUUID();

    // S1 enrolled in 2 courses -> must count ONCE in total and every grouping
    // S1: Male, Argentina, 18 on REF_DATE (18 a 24), Secondary complete via application
    // S2: Female, Uruguay, 17 (turns 18 day after REF_DATE -> 15 a 17), Secondary complete via
    // fallback
    // S3: Missing sex, missing birthDate, missing education, Argentina -> No informado buckets
    final var rows =
        List.of(
            new StudentDemographicEnrollmentRow(
                s1,
                p1,
                REF_DATE.minusYears(18),
                PersonSex.MALE,
                "Argentina",
                level1,
                "Nivel 1",
                1,
                false,
                EducationLevel.SECONDARY,
                true),
            new StudentDemographicEnrollmentRow(
                s1,
                p1,
                REF_DATE.minusYears(18),
                PersonSex.MALE,
                "Argentina",
                level1,
                "Nivel 1",
                1,
                null,
                null,
                null),
            new StudentDemographicEnrollmentRow(
                s2,
                p2,
                REF_DATE.minusYears(18).plusDays(1),
                PersonSex.FEMALE,
                "Uruguay",
                level1,
                "Nivel 1",
                1,
                null,
                null,
                null),
            new StudentDemographicEnrollmentRow(
                s3, p3, null, null, "Argentina", null, null, null, null, null, null));

    when(reportRepository.findAvailableLevels(eq(INSTITUTION_ID), eq(null), eq(true), any()))
        .thenReturn(List.of());
    when(reportRepository.findEffectiveEnrollments(
            eq(INSTITUTION_ID), eq(YEAR_2026_ID), eq(null), eq(null), eq(true), any()))
        .thenReturn(rows);
    when(reportRepository.findFallbackEducationByPeople(eq(INSTITUTION_ID), eq(Set.of(p1, p2, p3))))
        .thenReturn(
            List.of(
                new PersonEducationFallbackRow(
                    p2, false, EducationLevel.SECONDARY, true, Instant.now())));

    final var report = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, null, null, REF_DATE);

    assertThat(report.totalUniqueStudents()).isEqualTo(3);
    assertThat(report.highlights().maleCount()).isEqualTo(1);
    assertThat(report.highlights().argentinianCount()).isEqualTo(2);
    assertThat(report.highlights().secondaryCompletedCount()).isEqualTo(2);

    assertThat(report.byLevel())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("Nivel 1", 2), tuple("No informado", 1));
    assertThat(report.bySex())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("Femenino", 1), tuple("Masculino", 1), tuple("No informado", 1));
    assertThat(report.byNationality())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("Argentina", 2), tuple("Uruguay", 1));
    assertThat(report.bySecondaryEducation())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(tuple("Secundario completo", 2), tuple("No informado", 1));
    assertThat(report.byAgeRange())
        .extracting(i -> i.label(), i -> i.count())
        .containsExactly(
            tuple("15 a 17 años", 1), tuple("18 a 24 años", 1), tuple("No informado", 1));
  }

  @Test
  void returnsEmptyReportWithoutScopeOrForUnauthorizedTrainingPath() {
    when(businessDateProvider.today()).thenReturn(REF_DATE);
    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(PermissionAccess.none());

    final var noScope = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, null, null, null);
    assertThat(noScope.totalUniqueStudents()).isZero();
    assertThat(noScope.bySex()).isEmpty();

    when(authorization.managementAccess(PermissionCode.COURSE_ENROLLMENT_READ))
        .thenReturn(new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of(T1_ID)));

    final var forbiddenPath = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, T2_ID, null, null);
    assertThat(forbiddenPath.totalUniqueStudents()).isZero();
    verifyNoInteractions(reportRepository);
  }
}
