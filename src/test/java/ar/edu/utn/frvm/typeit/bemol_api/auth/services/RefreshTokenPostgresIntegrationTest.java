package ar.edu.utn.frvm.typeit.bemol_api.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.edu.utn.frvm.typeit.bemol_api.DatabaseMigrationTestSupport;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.RefreshToken;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.User;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.UserSession;
import ar.edu.utn.frvm.typeit.bemol_api.auth.exceptions.RefreshTokenReuseException;
import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.RefreshTokenRepository;
import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.UserSessionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.auth.payloads.requests.RefreshTokenRequest;
import ar.edu.utn.frvm.typeit.bemol_api.auth.payloads.responses.AuthResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData;
import ar.edu.utn.frvm.typeit.bemol_api.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class RefreshTokenPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  @Autowired private RefreshTokenUseCase useCase;
  @Autowired private RefreshTokenRepository refreshTokenRepository;
  @Autowired private UserSessionRepository userSessionRepository;
  @Autowired private EntityManager entityManager;
  @Autowired private PlatformTransactionManager transactionManager;
  @Autowired private StringRedisTemplate redis;

  @Test
  @DisplayName("Should commit family and session revocation after refresh token reuse")
  void execute_commitsRevocationAfterReuseException() {
    final Fixture fixture = createFixture(true);

    assertThatThrownBy(() -> useCase.execute(new RefreshTokenRequest(fixture.rawRefreshToken())))
        .isInstanceOf(RefreshTokenReuseException.class);

    inTransaction(
        () -> {
          assertThat(refreshTokenRepository.findByFamilyId(fixture.familyId()))
              .allMatch(mappedRefreshToken -> mappedRefreshToken.isRevoked());
          assertThat(userSessionRepository.findById(fixture.sessionId()))
              .get()
              .returns(false, mappedUserSession -> mappedUserSession.isActive());
          return null;
        });
  }

  @Test
  @DisplayName(
      "Should serialize concurrent rotation, replay within window, and revoke after window")
  void execute_serializesConcurrentRotation() throws Exception {
    final Fixture fixture = createFixture(false);
    final CountDownLatch ready = new CountDownLatch(2);
    final CountDownLatch start = new CountDownLatch(1);
    final Callable<AuthResponse> rotation =
        () -> {
          ready.countDown();
          assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
          return useCase.execute(new RefreshTokenRequest(fixture.rawRefreshToken()));
        };

    try (var executor = Executors.newFixedThreadPool(2)) {
      final var first = executor.submit(rotation);
      final var second = executor.submit(rotation);
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      start.countDown();

      final AuthResponse r1 = first.get(15, TimeUnit.SECONDS);
      final AuthResponse r2 = second.get(15, TimeUnit.SECONDS);
      assertThat(r1.tokens().refreshToken()).isEqualTo(r2.tokens().refreshToken());
      assertThat(r1.tokens().accessToken()).isEqualTo(r2.tokens().accessToken());
    }

    inTransaction(
        () -> {
          assertThat(refreshTokenRepository.findByFamilyId(fixture.familyId())).hasSize(2);
          return null;
        });

    // Once the replay window expires, reusing the old token revokes the family and session.
    redis.delete(
        "auth:refresh-replay:institutional:" + JwtService.hashToken(fixture.rawRefreshToken()));
    assertThatThrownBy(() -> useCase.execute(new RefreshTokenRequest(fixture.rawRefreshToken())))
        .isInstanceOf(RefreshTokenReuseException.class);

    inTransaction(
        () -> {
          assertThat(refreshTokenRepository.findByFamilyId(fixture.familyId()))
              .allMatch(mappedRefreshToken -> mappedRefreshToken.isRevoked());
          assertThat(userSessionRepository.findById(fixture.sessionId()))
              .get()
              .returns(false, mappedUserSession -> mappedUserSession.isActive());
          return null;
        });
  }

  @Test
  @DisplayName("Should round-trip Instant values through PostgreSQL timestamptz")
  void persist_roundTripsInstantThroughTimestamptz() {
    final Instant expiresAt = Instant.parse("2026-12-01T18:45:30.123456Z");
    final Fixture fixture = persistFixture(false, expiresAt);

    inTransaction(
        () -> {
          entityManager.clear();
          final RefreshToken found =
              refreshTokenRepository
                  .findByTokenHash(JwtService.hashToken(fixture.rawRefreshToken()))
                  .orElseThrow();
          assertThat(found.getExpiresAt()).isEqualTo(expiresAt);
          return null;
        });
  }

  private Fixture createFixture(final boolean revoked) {
    return persistFixture(revoked, Instant.now().plus(Duration.ofDays(7)));
  }

  private Fixture persistFixture(final boolean revoked, final Instant expiresAt) {
    return inTransaction(
        () -> {
          final String suffix = UUID.randomUUID().toString().substring(0, 8);
          final Institution institution =
              InstitutionalTestData.createInstitution(entityManager, "refresh-" + suffix);
          final String documentNumber =
              String.format("%08d", Math.floorMod(UUID.randomUUID().hashCode(), 100_000_000));
          final User user =
              InstitutionalTestData.createUser(entityManager, institution, documentNumber);
          final UserSession session =
              UserSession.builder()
                  .userId(user.getId())
                  .ipAddress("192.0.2.10")
                  .userAgent("PostgreSQL integration test")
                  .active(true)
                  .build();
          entityManager.persist(session);
          final String rawToken = "refresh-" + UUID.randomUUID();
          final String familyId = UUID.randomUUID().toString();
          entityManager.persist(
              RefreshToken.builder()
                  .sessionId(session.getId())
                  .tokenHash(JwtService.hashToken(rawToken))
                  .familyId(familyId)
                  .expiresAt(expiresAt)
                  .revoked(revoked)
                  .build());
          return new Fixture(rawToken, familyId, session.getId());
        });
  }

  private <T> T inTransaction(final Supplier<T> action) {
    return new TransactionTemplate(transactionManager).execute(status -> action.get());
  }

  private record Fixture(String rawRefreshToken, String familyId, UUID sessionId) {}
}
