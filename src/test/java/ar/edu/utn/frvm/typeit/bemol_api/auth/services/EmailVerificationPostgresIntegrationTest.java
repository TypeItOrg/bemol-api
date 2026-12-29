package ar.edu.utn.frvm.typeit.bemol_api.auth.services;

import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.createInstitution;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.person;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

import ar.edu.utn.frvm.typeit.bemol_api.DatabaseMigrationTestSupport;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.InstitutionalEmailVerificationToken;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.InstitutionalPasswordResetToken;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.User;
import ar.edu.utn.frvm.typeit.bemol_api.auth.enums.EmailVerificationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.auth.exceptions.InvalidEmailVerificationTokenException;
import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.InstitutionalEmailVerificationTokenRepository;
import ar.edu.utn.frvm.typeit.bemol_api.auth.payloads.requests.ConfirmEmailVerificationRequest;
import ar.edu.utn.frvm.typeit.bemol_api.auth.payloads.requests.ResendEmailVerificationRequest;
import ar.edu.utn.frvm.typeit.bemol_api.auth.payloads.requests.ResetPasswordRequest;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class EmailVerificationPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  @Autowired EntityManager em;
  @Autowired PlatformTransactionManager transactions;
  @Autowired InstitutionalEmailVerificationUseCase verification;
  @Autowired ResetInstitutionalPasswordUseCase resetPassword;
  @Autowired InstitutionalEmailVerificationTokenRepository tokens;
  @Autowired PasswordEncoder encoder;

  <T> T tx(Supplier<T> action) {
    return new TransactionTemplate(transactions).execute(status -> action.get());
  }

  record Fixture(UUID userId, UUID institutionId, String document, String raw) {}

  Fixture fixture() {
    final Instant now = Instant.now();
    return tx(
        () -> {
          final var institution = createInstitution(em, "verify-" + UUID.randomUUID());
          final Person person = person(institution, "76543210");
          em.persist(person);
          final User user =
              User.builder()
                  .institution(institution)
                  .person(person)
                  .password("encoded-password")
                  .emailVerificationStatus(EmailVerificationStatus.PENDING)
                  .build();
          em.persist(user);
          em.flush();
          final String raw = UUID.randomUUID().toString();
          em.persist(
              InstitutionalEmailVerificationToken.issue(
                  user,
                  RequestInstitutionalPasswordRecoveryUseCase.hash(raw),
                  now.minusSeconds(120),
                  Duration.ofHours(24)));
          return new Fixture(user.getId(), institution.getId(), person.getDocumentNumber(), raw);
        });
  }

  @Test
  void enforcesUniqueTokenPerUserWithoutReplacingExistingToken() {
    final Fixture f = fixture();
    final Instant now = Instant.now();
    assertThatThrownBy(
            () ->
                tx(
                    () -> {
                      em.persist(
                          InstitutionalEmailVerificationToken.issue(
                              em.find(User.class, f.userId()), "other", now, Duration.ofHours(24)));
                      em.flush();
                      return null;
                    }))
        .hasStackTraceContaining("email_verification_user_unique");
    assertThat(tx(() -> tokens.findByUser_Id(f.userId()).orElseThrow().getTokenHash()))
        .isEqualTo(RequestInstitutionalPasswordRecoveryUseCase.hash(f.raw()));
  }

  @Test
  void concurrentConfirmationsOnlyConsumeOnce() throws Exception {
    final Fixture f = fixture();
    final var ready = new CountDownLatch(2);
    final var start = new CountDownLatch(1);
    try (final var executor = Executors.newFixedThreadPool(2)) {
      Callable<Boolean> action =
          () -> {
            ready.countDown();
            assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
            try {
              verification.confirm(new ConfirmEmailVerificationRequest(f.raw()));
              return true;
            } catch (InvalidEmailVerificationTokenException expected) {
              return false;
            }
          };
      final var first = executor.submit(action);
      final var second = executor.submit(action);
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      start.countDown();
      assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
          .containsExactlyInAnyOrder(true, false);
    }
    assertThat(tx(() -> em.find(User.class, f.userId()).getEmailVerificationStatus()))
        .isEqualTo(EmailVerificationStatus.VERIFIED);
  }

  @Test
  void resendAndConfirmationSerializeWithoutConfirmingReplacedToken() throws Exception {
    final Fixture f = fixture();
    final var locked = new CountDownLatch(1);
    final var release = new CountDownLatch(1);
    try (final var executor = Executors.newFixedThreadPool(2)) {
      final var resend =
          executor.submit(
              () ->
                  tx(
                      () -> {
                        em.find(
                            User.class,
                            f.userId(),
                            jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                        locked.countDown();
                        await(release);
                        verification.resend(
                            new ResendEmailVerificationRequest(f.document(), f.institutionId()));
                        return null;
                      }));
      assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
      final var confirmation =
          executor.submit(() -> verification.confirm(new ConfirmEmailVerificationRequest(f.raw())));
      release.countDown();
      resend.get(15, TimeUnit.SECONDS);
      assertThatThrownBy(() -> confirmation.get(15, TimeUnit.SECONDS))
          .hasCauseInstanceOf(InvalidEmailVerificationTokenException.class);
    }
    assertThat(tx(() -> em.find(User.class, f.userId()).requiresEmailVerification())).isTrue();
  }

  @Test
  void concurrentResendsLeaveOneFreshToken() throws Exception {
    final Fixture f = fixture();
    final Instant beforeResend = Instant.now().minusSeconds(1);
    try (final var executor = Executors.newFixedThreadPool(2)) {
      final var first =
          executor.submit(
              () ->
                  verification.resend(
                      new ResendEmailVerificationRequest(f.document(), f.institutionId())));
      final var second =
          executor.submit(
              () ->
                  verification.resend(
                      new ResendEmailVerificationRequest(f.document(), f.institutionId())));
      first.get(15, TimeUnit.SECONDS);
      second.get(15, TimeUnit.SECONDS);
    }
    assertThat(tx(() -> tokens.findByUser_Id(f.userId()).orElseThrow().getIssuedAt()))
        .isAfter(beforeResend);
    assertThat(
            tx(
                () ->
                    tokens
                        .findByTokenHash(RequestInstitutionalPasswordRecoveryUseCase.hash(f.raw()))
                        .isEmpty()))
        .isTrue();
  }

  @Test
  void disabledAndDeletedAccountsPreserveUnusedTokenOnRejectedConfirmation() {
    final Fixture disabled = fixture();
    tx(
        () -> {
          em.find(User.class, disabled.userId()).updateAccess(false);
          return null;
        });
    assertThatThrownBy(
            () -> verification.confirm(new ConfirmEmailVerificationRequest(disabled.raw())))
        .isInstanceOf(InvalidEmailVerificationTokenException.class);
    assertThat(tx(() -> tokens.findByUser_Id(disabled.userId()).orElseThrow().getUsedAt()))
        .isNull();
    final Fixture deleted = fixture();
    tx(
        () -> {
          em.find(User.class, deleted.userId()).getPerson().delete();
          return null;
        });
    assertThatThrownBy(
            () -> verification.confirm(new ConfirmEmailVerificationRequest(deleted.raw())))
        .isInstanceOf(InvalidEmailVerificationTokenException.class);
    assertThat(tx(() -> tokens.findByUser_Id(deleted.userId()).orElseThrow().getUsedAt())).isNull();
  }

  @Test
  void pendingAccountCanResetPasswordWithoutBecomingVerified() {
    final Fixture f = fixture();
    tx(
        () -> {
          em.persist(
              InstitutionalPasswordResetToken.builder()
                  .user(em.find(User.class, f.userId()))
                  .tokenHash(RequestInstitutionalPasswordRecoveryUseCase.hash(f.raw() + "-reset"))
                  .expiresAt(Instant.now().plusSeconds(600))
                  .build());
          return null;
        });
    resetPassword.execute(
        new ResetPasswordRequest(f.raw() + "-reset", "password123", "password123"));
    assertThat(
            encoder.matches("password123", tx(() -> em.find(User.class, f.userId()).getPassword())))
        .isTrue();
    assertThat(tx(() -> em.find(User.class, f.userId()).isEnabled())).isFalse();
    verify(sessionRevocation).revokeInstitutionalSessionsForUser(f.userId());
  }

  static void await(CountDownLatch latch) {
    try {
      if (!latch.await(10, TimeUnit.SECONDS)) {
        throw new IllegalStateException("Timeout");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(exception);
    }
  }
}
