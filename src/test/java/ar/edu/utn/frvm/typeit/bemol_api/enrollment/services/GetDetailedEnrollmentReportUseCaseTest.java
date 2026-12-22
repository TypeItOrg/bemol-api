package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import static org.assertj.core.api.Assertions.assertThat;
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
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationCourseStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.interfaces.DetailedEnrollmentReportRepository;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentApplicationRow;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DetailedEnrollmentCourseRow;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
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
class GetDetailedEnrollmentReportUseCaseTest {

  private static final UUID INSTITUTION_ID = UUID.randomUUID();
  private static final UUID YEAR_2026_ID = UUID.randomUUID();
  private static final UUID T1_ID = UUID.randomUUID();
  private static final UUID T2_ID = UUID.randomUUID();
  private static final LocalDate REPORT_DATE = LocalDate.of(2026, 5, 15);

  @Mock private AcademicYearRepository academicYears;
  @Mock private DetailedEnrollmentReportRepository reportRepository;
  @Mock private ScopedAuthorizationService authorization;
  @Mock private BusinessDateProvider businessDateProvider;
  @Mock private AcademicYear year2026;

  private GetDetailedEnrollmentReportUseCase useCase;

  @BeforeEach
  void setUp() {
    useCase =
        new GetDetailedEnrollmentReportUseCase(
            academicYears, reportRepository, authorization, businessDateProvider);
    when(businessDateProvider.today()).thenReturn(REPORT_DATE);
    when(year2026.getYear()).thenReturn(2026);
    when(academicYears.findByIdAndInstitution_Id(YEAR_2026_ID, INSTITUTION_ID))
        .thenReturn(Optional.of(year2026));
  }

  @Test
  void computesExactAgeOnReportDateMarksMissingFieldsAndGroupsMultipleSpacesInOneRow() {
    when(authorization.managementAccess(PermissionCode.ENROLLMENT_APPLICATION_READ))
        .thenReturn(PermissionAccess.institution());

    final UUID appP1 = UUID.randomUUID();
    final UUID appP2 = UUID.randomUUID();
    final UUID level1Id = UUID.randomUUID();

    // P1 turns 20 exactly on REPORT_DATE; P2 turns 20 the day after REPORT_DATE (still 19)
    final var p1 =
        new DetailedEnrollmentApplicationRow(
            appP1,
            EnrollmentApplicationStatus.APPROVED,
            2026,
            "Ana",
            "Alvarez",
            "40000001",
            REPORT_DATE.minusYears(20),
            PersonSex.FEMALE,
            "Argentina",
            false,
            EducationLevel.SECONDARY,
            true,
            T1_ID,
            "Profesorado",
            "Mañana",
            true);
    final var p2 =
        new DetailedEnrollmentApplicationRow(
            appP2,
            EnrollmentApplicationStatus.APPROVED,
            2026,
            "Bruno",
            "Benitez",
            "40000002",
            REPORT_DATE.minusYears(20).plusDays(1),
            null,
            "Argentina",
            true,
            EducationLevel.SECONDARY,
            null,
            T1_ID,
            "Profesorado",
            null,
            null);

    final var courses =
        List.of(
            new DetailedEnrollmentCourseRow(
                appP1,
                UUID.randomUUID(),
                "Armonía",
                level1Id,
                "Nivel 1",
                1,
                null,
                EnrollmentApplicationCourseStatus.ENROLLED),
            new DetailedEnrollmentCourseRow(
                appP1,
                UUID.randomUUID(),
                "Piano",
                level1Id,
                "Nivel 1",
                1,
                "Piano",
                EnrollmentApplicationCourseStatus.ENROLLED),
            new DetailedEnrollmentCourseRow(
                appP2,
                UUID.randomUUID(),
                "Audioperceptiva",
                level1Id,
                "Nivel 1",
                1,
                null,
                EnrollmentApplicationCourseStatus.ENROLLED));

    when(reportRepository.findAvailableLevels(eq(INSTITUTION_ID), eq(T1_ID), eq(true), any()))
        .thenReturn(List.of());
    when(reportRepository.findApplications(
            eq(INSTITUTION_ID),
            eq(YEAR_2026_ID),
            eq(T1_ID),
            eq(null),
            eq(EnrollmentApplicationStatus.APPROVED),
            eq(true),
            any()))
        .thenReturn(List.of(p1, p2));
    when(reportRepository.findApplicationCourses(INSTITUTION_ID, List.of(appP1, appP2)))
        .thenReturn(courses);

    final var report =
        useCase.execute(
            INSTITUTION_ID, YEAR_2026_ID, T1_ID, null, EnrollmentApplicationStatus.APPROVED);

    assertThat(report.reportDate()).isEqualTo(REPORT_DATE);
    assertThat(report.totalApplications()).isEqualTo(2);
    assertThat(report.applications()).hasSize(2);

    final var row1 = report.applications().get(0);
    assertThat(row1.applicantFullName()).isEqualTo("Alvarez, Ana");
    assertThat(row1.age()).isEqualTo(20);
    assertThat(row1.sexLabel()).isEqualTo("Femenino");
    assertThat(row1.secondaryEducationStatus()).isEqualTo("Secundario completo");
    assertThat(row1.shift()).isEqualTo("Mañana");
    assertThat(row1.photoAndVoiceAuthorization()).isEqualTo("Autoriza");
    assertThat(row1.spaces())
        .extracting(s -> s.academicSpaceName())
        .containsExactly("Armonía", "Piano");

    final var row2 = report.applications().get(1);
    assertThat(row2.applicantFullName()).isEqualTo("Benitez, Bruno");
    assertThat(row2.age()).isEqualTo(19);
    assertThat(row2.sexLabel()).isEqualTo("No informado");
    assertThat(row2.secondaryEducationStatus()).isEqualTo("Secundario en curso");
    assertThat(row2.shift()).isEqualTo("No informado");
    assertThat(row2.photoAndVoiceAuthorization()).isEqualTo("No informado");
  }

  @Test
  void returnsEmptyReportWithoutScopeOrForUnauthorizedTrainingPath() {
    when(authorization.managementAccess(PermissionCode.ENROLLMENT_APPLICATION_READ))
        .thenReturn(PermissionAccess.none());

    final var empty = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, null, null, null);
    assertThat(empty.totalApplications()).isZero();
    assertThat(empty.applications()).isEmpty();

    when(authorization.managementAccess(PermissionCode.ENROLLMENT_APPLICATION_READ))
        .thenReturn(new PermissionAccess(AccessScope.TRAINING_PATHS, Set.of(T1_ID)));

    final var forbiddenPath = useCase.execute(INSTITUTION_ID, YEAR_2026_ID, T2_ID, null, null);
    assertThat(forbiddenPath.applications()).isEmpty();
    verifyNoInteractions(reportRepository);
  }
}
