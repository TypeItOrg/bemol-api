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
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilityDetailResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilityReportResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.InstrumentAvailabilitySummaryResponse;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstitutionalAcademicReportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstrumentAvailabilityDetailUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.services.GetInstrumentAvailabilityReportUseCase;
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
  private static final UUID INSTRUMENT_ID = UUID.randomUUID();

  @MockitoBean private InstitutionalCallerGuard institutionalCallerGuard;
  @MockitoBean private InitialRoleAssignmentGuard initialRoleAssignmentGuard;
  @MockitoBean private AuthorizationService authorizationService;
  @MockitoBean private GetInstitutionalAcademicReportUseCase institutionalReport;
  @MockitoBean private GetInstrumentAvailabilityReportUseCase instrumentAvailabilityReport;
  @MockitoBean private GetInstrumentAvailabilityDetailUseCase instrumentAvailabilityDetail;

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
  void deniesInstrumentSummaryAndDetailWith403ForUnauthorizedUser() throws Exception {
    when(authorizationService.hasPermission(any(), eq(PermissionCode.COURSE_ENROLLMENT_READ)))
        .thenReturn(false);

    mockMvc
        .perform(
            get("/api/v1/institutions/{institutionId}/academic-reports/instruments", INSTITUTION_ID)
                .param("academicYearId", YEAR_ID.toString())
                .principal(authentication()))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/instruments/{instrumentId}",
                    INSTITUTION_ID,
                    INSTRUMENT_ID)
                .param("academicYearId", YEAR_ID.toString())
                .principal(authentication()))
        .andExpect(status().isForbidden());

    verifyNoInteractions(instrumentAvailabilityReport, instrumentAvailabilityDetail);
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
            get("/api/v1/institutions/{institutionId}/academic-reports/instruments", INSTITUTION_ID)
                .param("academicYearId", YEAR_ID.toString())
                .principal(authentication()))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/instruments/{instrumentId}",
                    INSTITUTION_ID,
                    INSTRUMENT_ID)
                .param("academicYearId", YEAR_ID.toString())
                .principal(authentication()))
        .andExpect(status().isForbidden());

    verifyNoInteractions(instrumentAvailabilityReport, instrumentAvailabilityDetail);
  }

  @Test
  void returnsInstrumentSummaryAndDetailForAuthorizedUser() throws Exception {
    when(authorizationService.hasPermission(any(), eq(PermissionCode.COURSE_ENROLLMENT_READ)))
        .thenReturn(true);
    when(instrumentAvailabilityReport.execute(
            INSTITUTION_ID, YEAR_ID, TRAINING_PATH_ID, INSTRUMENT_ID))
        .thenReturn(
            new InstrumentAvailabilityReportResponse(
                2026,
                1,
                2,
                List.of(
                    new InstrumentAvailabilitySummaryResponse(
                        INSTRUMENT_ID, "Piano", 2, 2, 2, 4, 2, 2, List.of("Profesorado")))));
    when(instrumentAvailabilityDetail.execute(
            INSTITUTION_ID, INSTRUMENT_ID, YEAR_ID, TRAINING_PATH_ID))
        .thenReturn(
            new InstrumentAvailabilityDetailResponse(
                INSTRUMENT_ID, "Piano", 2026, 2, 2, 2, 4, 2, 2, List.of()));

    mockMvc
        .perform(
            get("/api/v1/institutions/{institutionId}/academic-reports/instruments", INSTITUTION_ID)
                .param("academicYearId", YEAR_ID.toString())
                .param("trainingPathId", TRAINING_PATH_ID.toString())
                .param("instrumentId", INSTRUMENT_ID.toString())
                .principal(authentication()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.instruments[0].instrumentName").value("Piano"))
        .andExpect(jsonPath("$.instruments[0].uniqueStudentCount").value(2));

    mockMvc
        .perform(
            get(
                    "/api/v1/institutions/{institutionId}/academic-reports/instruments/{instrumentId}",
                    INSTITUTION_ID,
                    INSTRUMENT_ID)
                .param("academicYearId", YEAR_ID.toString())
                .param("trainingPathId", TRAINING_PATH_ID.toString())
                .principal(authentication()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.instrumentName").value("Piano"))
        .andExpect(jsonPath("$.remainingCapacity").value(2));

    verify(instrumentAvailabilityReport)
        .execute(INSTITUTION_ID, YEAR_ID, TRAINING_PATH_ID, INSTRUMENT_ID);
    verify(instrumentAvailabilityDetail)
        .execute(INSTITUTION_ID, INSTRUMENT_ID, YEAR_ID, TRAINING_PATH_ID);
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
