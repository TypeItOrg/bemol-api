package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.PlatformSession;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.User;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.UserSession;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.InstitutionalAccessTokenInput;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.JwtService;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.PlatformAccessTokenInput;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.support.AuthTestData;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class HttpContractsPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  @Autowired private EntityManager entityManager;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private MockMvc http;
  @Autowired private JwtService jwtService;

  @Test
  @DisplayName(
      "Email verification routes stay public, validate input, and keep change-email retired")
  void emailVerificationRoutesKeepPublicContractAndRejectInvalidInput() throws Exception {
    final UUID institutionId = UUID.randomUUID();
    fixtures.insertTestInstitution(institutionId);
    final String identity =
        "\"institutionId\":\"" + institutionId + "\",\"documentNumber\":\"12345678\"";

    http.perform(
            post("/api/v1/auth/email-verification/resend")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{" + identity + "}"))
        .andExpect(status().isNoContent());

    http.perform(
            post("/api/v1/auth/email-verification/confirm")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"invalid\"}"))
        .andExpect(status().isBadRequest());

    http.perform(
            post("/api/v1/auth/email-verification/confirm")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + "a".repeat(43) + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    http.perform(
            post("/api/v1/auth/email-verification/change-email")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{" + identity + ",\"email\":\"changed@example.test\",\"password\":\"dummy\"}"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("Retired auth endpoints are not exposed and blank refresh returns fieldErrors")
  void retiredAuthEndpointsAreNotExposedAndBlankRefreshReturnsFieldError() throws Exception {
    final var actor = institutionalActor("98100001");

    for (final String path :
        List.of("/api/v1/auth/register", "/auth/register", "/api/v1/auth/login")) {
      http.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
          .andExpect(status().isUnauthorized());
      http.perform(
              post(path)
                  .header(HttpHeaders.AUTHORIZATION, bearer(actor.token()))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{}"))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.status").value(404));
    }

    http.perform(
            post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.message").value("Se encontraron errores de validación."))
        .andExpect(
            jsonPath("$.fieldErrors.refreshToken")
                .value("El token de actualización es requerido."));
  }

  @Test
  @DisplayName(
      "Passkey routes enforce JWT boundaries, payload validation, and recent-auth error code")
  void passkeyRoutesEnforceSecurityValidationAndRecentAuthCode() throws Exception {
    final var institutional = institutionalActor("98100002");
    final String platformToken = platformAdminToken();

    http.perform(get("/api/v1/auth/passkeys")).andExpect(status().isUnauthorized());

    http.perform(
            get("/api/v1/auth/passkeys").header(HttpHeaders.AUTHORIZATION, bearer(platformToken)))
        .andExpect(status().isForbidden());

    http.perform(
            post("/api/v1/auth/re-authenticate")
                .header(HttpHeaders.AUTHORIZATION, bearer(platformToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"password123\"}"))
        .andExpect(status().isForbidden());

    http.perform(
            get("/api/v1/auth/passkeys")
                .header(HttpHeaders.AUTHORIZATION, bearer(institutional.token())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.maxActivePasskeys").isNumber());

    http.perform(
            post("/api/v1/auth/passkeys/authentication/options")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginAttemptId\":\"\"}"))
        .andExpect(status().isBadRequest());

    http.perform(
            post("/api/v1/auth/passkeys/registration/options")
                .header(HttpHeaders.AUTHORIZATION, bearer(institutional.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"label\":\"\"}"))
        .andExpect(status().isBadRequest());

    final UUID passkeyId = UUID.randomUUID();
    http.perform(
            patch("/api/v1/auth/passkeys/{id}", passkeyId)
                .header(HttpHeaders.AUTHORIZATION, bearer(institutional.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"label\":\"" + "x".repeat(101) + "\"}"))
        .andExpect(status().isBadRequest());

    http.perform(
            delete("/api/v1/auth/passkeys/{id}", passkeyId)
                .header(HttpHeaders.AUTHORIZATION, bearer(institutional.token())))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("RECENT_AUTHENTICATION_REQUIRED"));
  }

  @Test
  @DisplayName("Academic, course, and role routes validate query lengths and nested payloads")
  void academicAndRoleEndpointsValidateQueryAndNestedPayloads() throws Exception {
    final UUID institutionId = UUID.randomUUID();
    final UUID personId = UUID.randomUUID();
    fixtures.insertTestInstitution(institutionId);
    fixtures.insertPerson(personId, institutionId, "98100003", false);
    final var adminAuth = platformAdminAuth();

    http.perform(
            get("/api/v1/admin/institutions/{institutionId}/academic-years", institutionId)
                .with(AuthTestData.authentication(adminAuth))
                .param("search", "a".repeat(101)))
        .andExpect(status().isBadRequest());

    final UUID spaceId = UUID.randomUUID();
    final UUID yearId = UUID.randomUUID();
    http.perform(
            post("/api/v1/admin/institutions/{institutionId}/courses", institutionId)
                .with(AuthTestData.authentication(adminAuth))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"studyPlanSpaceId\":\""
                        + spaceId
                        + "\",\"academicYearId\":\""
                        + yearId
                        + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors.classes").exists());

    http.perform(
            post("/api/v1/admin/institutions/{institutionId}/courses", institutionId)
                .with(AuthTestData.authentication(adminAuth))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "studyPlanSpaceId": "%s",
                      "academicYearId": "%s",
                      "classes": [{
                        "teacherIds": [null],
                        "days": [null, {
                          "dayOfWeek": "MONDAY",
                          "capacity": 10,
                          "periodDurationMinutes": null,
                          "schedules": [null]
                        }]
                      }]
                    }
                    """
                        .formatted(spaceId, yearId)))
        .andExpect(status().isBadRequest());

    final UUID roleId = UUID.randomUUID();
    http.perform(
            post(
                    "/api/v1/admin/institutions/{institutionId}/people/{personId}/roles",
                    institutionId,
                    personId)
                .with(AuthTestData.authentication(adminAuth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"roleId\":\"" + roleId + "\"}"))
        .andExpect(status().isBadRequest());

    http.perform(
            post(
                    "/api/v1/admin/institutions/{institutionId}/people/{personId}/roles",
                    institutionId,
                    personId)
                .with(AuthTestData.authentication(adminAuth))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"roleId\":\""
                        + roleId
                        + "\",\"accessScope\":\"TRAINING_PATHS\",\"trainingPathIds\":[\""
                        + institutionId
                        + "\",\""
                        + institutionId
                        + "\"]}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("Geography catalog routes paginate results and return 404 for missing parents")
  void geographyCatalogEndpointsReturnPaginatedDataAndNotFoundForMissingParents() throws Exception {
    for (final String path : List.of("/api/v1/countries", "/api/v1/provinces", "/api/v1/cities")) {
      http.perform(get(path))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.items").isArray())
          .andExpect(jsonPath("$.page").value(0))
          .andExpect(jsonPath("$.size").value(10))
          .andExpect(jsonPath("$.totalItems").isNumber())
          .andExpect(jsonPath("$.totalPages").isNumber());
    }

    final UUID missing = UUID.randomUUID();
    http.perform(get("/api/v1/countries/{countryId}/provinces", missing))
        .andExpect(status().isNotFound());
    http.perform(get("/api/v1/provinces/{provinceId}/cities", missing))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Grade endpoints forbid callers lacking publish permission or teacher assignment")
  void gradeEndpointsEnforcePublishAndTeacherBoundaries() throws Exception {
    final var actor = institutionalActor("98100004");
    final UUID classId = UUID.randomUUID();
    final UUID enrollmentId = UUID.randomUUID();

    http.perform(
            get(
                    "/api/v1/institutions/{institutionId}/course-classes/{classId}/grades/pending-summary",
                    actor.institutionId(),
                    classId)
                .header(HttpHeaders.AUTHORIZATION, bearer(actor.token())))
        .andExpect(status().isForbidden());

    http.perform(
            get(
                    "/api/v1/institutions/{institutionId}/teacher/classes/{classId}/enrollments/{enrollmentId}/grades",
                    actor.institutionId(),
                    classId,
                    enrollmentId)
                .header(HttpHeaders.AUTHORIZATION, bearer(actor.token())))
        .andExpect(status().isForbidden());
  }

  private InstitutionalActor institutionalActor(final String document) {
    final UUID institutionId = UUID.randomUUID();
    final UUID personId = UUID.randomUUID();
    fixtures.insertTestInstitution(institutionId);
    fixtures.insertPerson(personId, institutionId, document, false);
    final String token =
        requireNonNull(
            new TransactionTemplate(transactions)
                .execute(
                    tx -> {
                      final var user =
                          User.builder()
                              .institution(entityManager.find(Institution.class, institutionId))
                              .person(entityManager.find(Person.class, personId))
                              .password("test-password-hash")
                              .build();
                      entityManager.persist(user);
                      final var session =
                          UserSession.builder()
                              .userId(user.getId())
                              .user(user)
                              .ipAddress("127.0.0.1")
                              .userAgent("http-contract-test")
                              .build();
                      entityManager.persist(session);
                      return jwtService.generateAccessToken(
                          new InstitutionalAccessTokenInput(
                              user.getId(), personId, institutionId, document, session.getId()));
                    }));
    return new InstitutionalActor(institutionId, personId, token);
  }

  private String platformAdminToken() {
    final UUID accountId =
        requireNonNull(
            jdbcTemplate.queryForObject(
                "SELECT platform_account_id FROM platform_accounts WHERE email = ?",
                UUID.class,
                "admin@plataforma.com"));
    final UUID sessionId =
        requireNonNull(
            new TransactionTemplate(transactions)
                .execute(
                    tx -> {
                      final var session =
                          PlatformSession.builder()
                              .platformAccountId(accountId)
                              .ipAddress("127.0.0.1")
                              .userAgent("http-contract-test")
                              .build();
                      entityManager.persist(session);
                      return session.getId();
                    }));
    return jwtService.generatePlatformAccessToken(
        new PlatformAccessTokenInput(accountId, "admin@plataforma.com", sessionId));
  }

  private TestingAuthenticationToken platformAdminAuth() {
    final UUID accountId =
        requireNonNull(
            jdbcTemplate.queryForObject(
                "SELECT platform_account_id FROM platform_accounts WHERE email = ?",
                UUID.class,
                "admin@plataforma.com"));
    return new TestingAuthenticationToken(
        AuthTestData.platformPrincipal(accountId), "", "ROLE_PLATFORM_ADMIN");
  }

  private static String bearer(final String token) {
    return "Bearer " + token;
  }

  private record InstitutionalActor(UUID institutionId, UUID personId, String token) {}
}
