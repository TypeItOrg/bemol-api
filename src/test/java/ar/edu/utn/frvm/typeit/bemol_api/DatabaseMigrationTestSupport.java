package ar.edu.utn.frvm.typeit.bemol_api;

import static java.util.Objects.requireNonNull;
import static org.mockito.Mockito.when;

import ar.edu.utn.frvm.typeit.bemol_api.auth.filters.JwtAuthenticatedUser;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.InstitutionalAccountManagementUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.SessionRevocationService;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.ScopedAuthorizationService;
import ar.edu.utn.frvm.typeit.bemol_api.common.storage.StorageService;
import ar.edu.utn.frvm.typeit.bemol_api.support.AuthTestData;
import ar.edu.utn.frvm.typeit.bemol_api.support.IntegrationTest;
import ar.edu.utn.frvm.typeit.bemol_api.support.SharedTestContainers;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(DatabaseMigrationTestSupport.FastTestPasswordEncoderConfig.class)
@IntegrationTest
public abstract class DatabaseMigrationTestSupport {

  @TestConfiguration
  static class FastTestPasswordEncoderConfig {
    @Bean
    @Primary
    PasswordEncoder fastTestPasswordEncoder() {
      return new BCryptPasswordEncoder(4);
    }
  }

  @Autowired protected JdbcTemplate jdbcTemplate;
  @Autowired protected CacheManager cacheManager;
  @Autowired private MockMvc supportMockMvc;
  @MockitoBean protected JavaMailSender javaMailSender;
  @MockitoSpyBean protected StorageService storageService;
  @MockitoSpyBean protected SessionRevocationService sessionRevocation;
  @MockitoSpyBean protected InstitutionalAccountManagementUseCase institutionalAccountManagement;

  @MockitoSpyBean(name = "scopedAuthorization")
  protected ScopedAuthorizationService scopedAuthorization;

  protected MigrationFixtures fixtures;

  @BeforeEach
  void createFixtures() {
    fixtures = new MigrationFixtures(jdbcTemplate);
    when(javaMailSender.createMimeMessage())
        .thenAnswer(ignored -> new MimeMessage(Session.getInstance(new Properties())));
    clearCaches();
  }

  protected void authenticatePlatformAdministrator() {
    final var id =
        jdbcTemplate.queryForObject(
            "SELECT platform_account_id FROM platform_accounts WHERE email = ?",
            UUID.class,
            "admin@plataforma.com");
    SecurityContextHolder.getContext()
        .setAuthentication(
            new TestingAuthenticationToken(
                AuthTestData.platformPrincipal(requireNonNull(id)), "", "ROLE_PLATFORM_ADMIN"));
  }

  protected Authentication authenticateInstitutionalSession(
      final UUID institutionId, final UUID personId, final String documentNumber) {
    final var existingUsers =
        jdbcTemplate.queryForList(
            "SELECT user_id FROM users WHERE person_id = ? AND institution_id = ?",
            UUID.class,
            personId,
            institutionId);
    final UUID userId;
    if (existingUsers.isEmpty()) {
      userId = UUID.randomUUID();
      jdbcTemplate.update(
          """
          INSERT INTO users (user_id, person_id, institution_id, password, enabled, email_verification_status, email_verified_at, created_at, updated_at)
          VALUES (?, ?, ?, '$2a$10$dummyhashfortestsession000000000000000000000000000000', true, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
          """,
          userId,
          personId,
          institutionId);
    } else {
      userId = existingUsers.getFirst();
    }
    final UUID sessionId = UUID.randomUUID();
    jdbcTemplate.update(
        """
        INSERT INTO user_sessions (user_session_id, user_id, ip_address, user_agent, remember_me, active, started_at)
        VALUES (?, ?, '127.0.0.1', 'integration-test', false, true, CURRENT_TIMESTAMP)
        """,
        sessionId,
        userId);
    final var principal =
        JwtAuthenticatedUser.builder()
            .userId(userId)
            .personId(personId)
            .documentNumber(documentNumber)
            .institutionId(institutionId)
            .sessionId(sessionId)
            .tokenId("test-" + sessionId)
            .build();
    final var authentication =
        new TestingAuthenticationToken(principal, "", "ROLE_INSTITUTIONAL_USER");
    SecurityContextHolder.getContext().setAuthentication(authentication);
    return authentication;
  }

  protected ResultActions performWithCurrentAuth(final MockHttpServletRequestBuilder request)
      throws Exception {
    final var current = requireNonNull(SecurityContextHolder.getContext().getAuthentication());
    try {
      return supportMockMvc.perform(request.with(AuthTestData.authentication(current)));
    } finally {
      SecurityContextHolder.getContext().setAuthentication(current);
    }
  }

  @AfterEach
  void clearTestAuthentication() {
    SecurityContextHolder.clearContext();
    clearCaches();
  }

  private void clearCaches() {
    for (final String name : cacheManager.getCacheNames()) {
      final Cache cache = cacheManager.getCache(name);
      if (cache != null) {
        cache.clear();
      }
    }
  }

  @DynamicPropertySource
  static void infrastructureProperties(final DynamicPropertyRegistry registry) {
    SharedTestContainers.ensureStarted();
    registry.add("spring.datasource.url", SharedTestContainers::primaryDatabaseJdbcUrl);
    registry.add("spring.datasource.username", SharedTestContainers::postgresUsername);
    registry.add("spring.datasource.password", SharedTestContainers::postgresPassword);
    registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    registry.add("spring.datasource.hikari.maximum-pool-size", () -> 10);
    registry.add("spring.datasource.hikari.connection-init-sql", () -> "SET TIME ZONE 'UTC'");
    registry.add("spring.data.redis.host", SharedTestContainers::redisHost);
    registry.add("spring.data.redis.port", SharedTestContainers::redisPort);
    registry.add("spring.cache.type", () -> "redis");
    registry.add("spring.flyway.enabled", () -> true);
    registry.add("spring.flyway.locations", () -> "classpath:db/migration,classpath:db/dev");
    registry.add("spring.flyway.sql-migration-prefix", () -> "");
    registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    registry.add("app.auth.refresh-replay.ttl", () -> "1m");
    registry.add("management.health.mail.enabled", () -> false);
    registry.add("management.endpoints.enabled-by-default", () -> false);
    registry.add("springdoc.api-docs.enabled", () -> false);
    registry.add("springdoc.swagger-ui.enabled", () -> false);
    registry.add("spring.jmx.enabled", () -> false);
    registry.add("spring.main.banner-mode", () -> "off");
    registry.add("app.mail.from", () -> "no-reply@example.test");
    registry.add("app.auth.password-recovery.frontend-url", () -> "http://localhost:3000");
    registry.add("app.auth.password-recovery.token-expiration", () -> "30m");
  }
}
