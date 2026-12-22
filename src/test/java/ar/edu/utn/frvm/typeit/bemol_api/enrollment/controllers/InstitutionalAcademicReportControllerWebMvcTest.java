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
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.DemographicHighlightsResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.StudentDemographicReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetStudentDemographicReportUseCase;
import java.time.LocalDate;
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
  private static final UUID LEVEL_ID = UUID.randomUUID();

  @MockitoBean private InstitutionalCallerGuard institutionalCallerGuard;
  @MockitoBean private InitialRoleAssignmentGuard initialRoleAssignmentGuard;
  @MockitoBean private AuthorizationService authorizationService;
  @MockitoBean private GetInstitutionalAcademicReportUseCase institutionalReport;
  @MockitoBean private GetStudentDemographicReportUseCase demographicReport;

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
  void deniesDemographicsWith403ForUnauthorizedUser() throws Exception {
    when(authorizationService.hasPermission(any(), eq(PermissionCode.COURSE_ENROLLMENT_READ)))
        .thenReturn(false);

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/demographics",
                    INSTITUTION_ID)
                .param("academicYearId", YEAR_ID.toString())
                .principal(authentication()))
        .andExpect(status().isForbidden());

    verifyNoInteractions(demographicReport);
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
                    "/api/v1/institutions/{institutionId}/academic-reports/demographics",
                    INSTITUTION_ID)
                .param("academicYearId", YEAR_ID.toString())
                .principal(authentication()))
        .andExpect(status().isForbidden());

    verifyNoInteractions(demographicReport);
  }

  @Test
  void returnsDemographicsForAuthorizedUser() throws Exception {
    final var refDate = LocalDate.of(2026, 6, 30);
    when(authorizationService.hasPermission(any(), eq(PermissionCode.COURSE_ENROLLMENT_READ)))
        .thenReturn(true);
    when(demographicReport.execute(INSTITUTION_ID, YEAR_ID, TRAINING_PATH_ID, LEVEL_ID, refDate))
        .thenReturn(
            new StudentDemographicReportResponse(
                2026,
                refDate,
                3,
                new DemographicHighlightsResponse(1, 2, 2),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()));

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/demographics",
                    INSTITUTION_ID)
                .param("academicYearId", YEAR_ID.toString())
                .param("trainingPathId", TRAINING_PATH_ID.toString())
                .param("academicLevelId", LEVEL_ID.toString())
                .param("referenceDate", "2026-06-30")
                .principal(authentication()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalUniqueStudents").value(3))
        .andExpect(jsonPath("$.highlights.maleCount").value(1))
        .andExpect(jsonPath("$.highlights.argentinianCount").value(2))
        .andExpect(jsonPath("$.highlights.secondaryCompletedCount").value(2));

    verify(demographicReport).execute(INSTITUTION_ID, YEAR_ID, TRAINING_PATH_ID, LEVEL_ID, refDate);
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
