package ar.edu.utn.frvm.typeit.bemol_api.enrollment.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.IsPlatformSessionActiveUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.IsSessionActiveUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.JwtService;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.TokenBlacklistService;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.security.InstitutionAccessAspect;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.security.PermissionAuthorizationAspect;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.security.RoleAuthorizationAspect;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.AuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.InitialRoleAssignmentGuard;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.InstitutionalCallerGuard;
import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.GlobalExceptionHandler;
import ar.edu.utn.frvm.typeit.bemol_api.config.WebConfig;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.AcademicEnrollmentStatus;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.SpaceAcademicResultCategory;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultStudentResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.SpaceAcademicResultsReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetSpaceAcademicResultDetailUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetSpaceAcademicResultsReportUseCase;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.PathMatcher;

@WebMvcTest(InstitutionalAcademicReportController.class)
@Import({
  RoleAuthorizationAspect.class,
  InstitutionAccessAspect.class,
  PermissionAuthorizationAspect.class,
  GlobalExceptionHandler.class,
  WebConfig.class
})
@AutoConfigureMockMvc(addFilters = false)
@EnableAspectJAutoProxy
class InstitutionalAcademicReportControllerWebMvcTest {

  private static final UUID INSTITUTION_ID = UUID.randomUUID();
  private static final UUID YEAR_ID = UUID.randomUUID();
  private static final UUID TRAINING_PATH_ID = UUID.randomUUID();
  private static final UUID STUDY_PLAN_ID = UUID.randomUUID();
  private static final UUID LEVEL_ID = UUID.randomUUID();
  private static final UUID SPACE_ID = UUID.randomUUID();

  @MockitoBean private InstitutionalCallerGuard institutionalCallerGuard;
  @MockitoBean private InitialRoleAssignmentGuard initialRoleAssignmentGuard;
  @MockitoBean private AuthorizationService authorizationService;
  @MockitoBean private GetInstitutionalAcademicReportUseCase institutionalReport;
  @MockitoBean private GetSpaceAcademicResultsReportUseCase spaceResultsReport;
  @MockitoBean private GetSpaceAcademicResultDetailUseCase spaceResultDetail;

  @MockitoBean private PathMatcher pathMatcher;
  @MockitoBean private AuthenticationEntryPoint authenticationEntryPoint;
  @MockitoBean private JwtService jwtService;
  @MockitoBean private TokenBlacklistService tokenBlacklistService;
  @MockitoBean private IsSessionActiveUseCase isSessionActiveUseCase;
  @MockitoBean private IsPlatformSessionActiveUseCase isPlatformSessionActiveUseCase;

  @Autowired private MockMvc mockMvc;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void deniesSummaryAndDetailEndpointsWith403ForUnauthorizedUser() throws Exception {
    when(authorizationService.hasPermission(any(), eq(PermissionCode.COURSE_ENROLLMENT_READ)))
        .thenReturn(false);

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/space-results",
                    INSTITUTION_ID)
                .principal(authentication()))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/space-results/{spaceId}/students",
                    INSTITUTION_ID,
                    SPACE_ID)
                .principal(authentication()))
        .andExpect(status().isForbidden());

    verifyNoInteractions(spaceResultsReport, spaceResultDetail);
  }

  @Test
  void deniesCrossInstitutionAccessWith403() throws Exception {
    when(authorizationService.hasPermission(any(), eq(PermissionCode.COURSE_ENROLLMENT_READ)))
        .thenReturn(true);
    doThrow(new AccessDeniedException("Other institution"))
        .when(institutionalCallerGuard)
        .ensureCallerBelongsToInstitution(any(), eq(INSTITUTION_ID));

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/space-results",
                    INSTITUTION_ID)
                .principal(authentication()))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/space-results/{spaceId}/students",
                    INSTITUTION_ID,
                    SPACE_ID)
                .principal(authentication()))
        .andExpect(status().isForbidden());

    verifyNoInteractions(spaceResultsReport, spaceResultDetail);
  }

  @Test
  void returnsSpaceResultsSummaryAndDetailForAuthorizedUser() throws Exception {
    when(authorizationService.hasPermission(any(), eq(PermissionCode.COURSE_ENROLLMENT_READ)))
        .thenReturn(true);
    when(spaceResultsReport.execute(
            INSTITUTION_ID, YEAR_ID, TRAINING_PATH_ID, STUDY_PLAN_ID, LEVEL_ID))
        .thenReturn(new SpaceAcademicResultsReportResponse(2, 1, List.of(), List.of()));
    when(spaceResultDetail.execute(
            INSTITUTION_ID, SPACE_ID, YEAR_ID, SpaceAcademicResultCategory.APPROVED))
        .thenReturn(
            new SpaceAcademicResultDetailResponse(
                SPACE_ID,
                "Espacio X",
                TRAINING_PATH_ID,
                "T1",
                STUDY_PLAN_ID,
                "Plan P1",
                1,
                LEVEL_ID,
                "Nivel 1",
                2,
                1,
                List.of(
                    new SpaceAcademicResultStudentResponse(
                        UUID.randomUUID(),
                        "Alvarez, Ana",
                        "40111222",
                        "LEG-1",
                        AcademicEnrollmentStatus.PASSED,
                        2026,
                        Instant.parse("2026-12-01T12:00:00Z")))));

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/space-results",
                    INSTITUTION_ID)
                .param("academicYearId", YEAR_ID.toString())
                .param("trainingPathId", TRAINING_PATH_ID.toString())
                .param("studyPlanId", STUDY_PLAN_ID.toString())
                .param("academicLevelId", LEVEL_ID.toString())
                .principal(authentication()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.approvedTotal").value(2))
        .andExpect(jsonPath("$.regularizedTotal").value(1));

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/space-results/{spaceId}/students",
                    INSTITUTION_ID,
                    SPACE_ID)
                .param("academicYearId", YEAR_ID.toString())
                .param("category", "APPROVED")
                .principal(authentication()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.academicSpaceName").value("Espacio X"))
        .andExpect(jsonPath("$.students[0].academicStatus").value("PASSED"));

    verify(spaceResultsReport)
        .execute(INSTITUTION_ID, YEAR_ID, TRAINING_PATH_ID, STUDY_PLAN_ID, LEVEL_ID);
    verify(spaceResultDetail)
        .execute(INSTITUTION_ID, SPACE_ID, YEAR_ID, SpaceAcademicResultCategory.APPROVED);
  }

  private TestingAuthenticationToken authentication() {
    final var user =
        JwtAuthenticatedUser.builder()
            .userId(UUID.randomUUID())
            .personId(UUID.randomUUID())
            .documentNumber("35123456")
            .institutionId(INSTITUTION_ID)
            .sessionId(UUID.randomUUID())
            .tokenId("token-id")
            .build();
    final var auth = new TestingAuthenticationToken(user, "");
    auth.setAuthenticated(true);
    return auth;
  }
}
