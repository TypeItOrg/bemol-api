package ar.edu.utn.frvm.typeit.bemol_api;

import static ar.edu.utn.frvm.typeit.bemol_api.support.AuthTestData.authentication;
import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ar.edu.utn.frvm.typeit.bemol_api.support.IntegrationTest;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@SpringBootTest(
    properties = {
      "management.health.mail.enabled=false",
      "app.mail.from=no-reply@example.test",
      "app.contact.recipient=equipo@example.test"
    })
@AutoConfigureMockMvc
class ContactRequestPostgresIntegrationTest extends DatabaseMigrationTestSupport {
  private static final int ACCEPTED = 204;
  private static final int LIMITED = 429;
  private static final int UNAVAILABLE = 503;

  @Autowired MockMvc mvc;
  @Autowired StringRedisTemplate redis;
  @MockitoBean JavaMailSender smtp;
  private OffsetDateTime startedAt = OffsetDateTime.MIN;

  @BeforeEach
  void startWithoutHistory() {
    redis.delete(requireNonNull(redis.keys("bemol:contact:*")));
    // The audit log is append-only: each test reads what came after it started.
    startedAt =
        requireNonNull(
            jdbcTemplate.queryForObject("SELECT clock_timestamp()", OffsetDateTime.class));
    when(smtp.createMimeMessage())
        .thenAnswer(ignored -> new MimeMessage(Session.getInstance(new Properties())));
  }

  @Test
  void auditsWhoLeftTheirEmailAndFindsThemByAddress() throws Exception {
    assertThat(contact("ana@example.test", "192.0.2.10")).isEqualTo(ACCEPTED);

    assertThat(events())
        .singleElement()
        .satisfies(
            event ->
                assertThat(event)
                    .containsEntry("action", "EMAIL_SENT")
                    .containsEntry("actor_kind", "ANONYMOUS")
                    .containsEntry("email", "ana@example.test")
                    .containsEntry("ip", "192.0.2.10")
                    .containsEntry("agent", "Navegador de prueba"));
    assertThat(foundBySearching("192.0.2.10")).contains("ana@example.test");
    assertThat(foundBySearching("ana@example.test")).contains("192.0.2.10");
    assertThat(foundBySearching("192.0.2.99")).doesNotContain("ana@example.test");
  }

  @Test
  void sendsTheSameEmailOnlyOnceADay() throws Exception {
    assertThat(contact("ana@example.test", "192.0.2.10")).isEqualTo(ACCEPTED);
    assertThat(contact("ANA@example.test", "198.51.100.7")).isEqualTo(ACCEPTED);

    verify(smtp, times(1)).send(any(MimeMessage.class));
    assertThat(events())
        .extracting(event -> event.get("action"))
        .containsExactly("EMAIL_SENT", "EMAIL_BLOCKED");
    assertThat(requireNonNull(events().getLast().get("reason")).toString()).contains("24 horas");
  }

  @Test
  void stopsAConnectionAfterThreeAttemptsAndItsAuditAfterTwenty() throws Exception {
    for (int attempt = 1; attempt <= 3; attempt++) {
      assertThat(contact("v" + attempt + "@example.test", "192.0.2.10")).isEqualTo(ACCEPTED);
    }
    for (int attempt = 4; attempt <= 25; attempt++) {
      assertThat(contact("v" + attempt + "@example.test", "192.0.2.10")).isEqualTo(LIMITED);
    }

    verify(smtp, times(3)).send(any(MimeMessage.class));
    assertThat(events()).hasSize(20);
    assertThat(contact("otra@example.test", "192.0.2.11")).isEqualTo(ACCEPTED);
  }

  @Test
  void countsAWholeIpv6NetworkAsOneConnection() throws Exception {
    for (int host = 1; host <= 3; host++) {
      assertThat(contact("v" + host + "@example.test", "2001:db8:1:1::" + host))
          .isEqualTo(ACCEPTED);
    }

    assertThat(contact("v4@example.test", "2001:db8:1:1:abcd::9")).isEqualTo(LIMITED);
    assertThat(contact("v5@example.test", "2001:db8:1:2::1")).isEqualTo(ACCEPTED);
  }

  @Test
  void holdsTheWholeSiteToTenAnHour() throws Exception {
    for (int visitor = 1; visitor <= 10; visitor++) {
      assertThat(contact("v" + visitor + "@example.test", "192.0.2." + visitor))
          .isEqualTo(ACCEPTED);
    }

    assertThat(contact("v11@example.test", "192.0.2.11")).isEqualTo(UNAVAILABLE);
    verify(smtp, times(10)).send(any(MimeMessage.class));
    assertThat(events().getLast())
        .containsEntry("action", "EMAIL_BLOCKED")
        .containsEntry("email", "v11@example.test");
  }

  @Test
  void letsTheVisitorRetryWhenTheMessageDidNotLeave() throws Exception {
    doThrow(new MailSendException("smtp")).when(smtp).send(any(MimeMessage.class));
    for (int attempt = 1; attempt <= 4; attempt++) {
      assertThat(contact("ana@example.test", "192.0.2.10")).isGreaterThanOrEqualTo(500);
    }

    doNothing().when(smtp).send(any(MimeMessage.class));
    assertThat(contact("ana@example.test", "192.0.2.10")).isEqualTo(ACCEPTED);
  }

  private int contact(final String email, final String ip) throws Exception {
    return mvc.perform(
            post("/api/v1/contact")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}")
                .header("User-Agent", "Navegador de prueba")
                .with(
                    request -> {
                      request.setRemoteAddr(ip);
                      return request;
                    }))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  private String foundBySearching(final String search) throws Exception {
    authenticatePlatformAdministrator();
    final var actor = requireNonNull(SecurityContextHolder.getContext().getAuthentication());
    return mvc.perform(
            get("/api/v1/admin/audit-events")
                .param("module", "EMAILS")
                .param("mailType", "CONTACT_REQUEST")
                .param("search", search)
                .with(authentication(actor)))
        .andReturn()
        .getResponse()
        .getContentAsString();
  }

  private List<Map<String, @Nullable Object>> events() {
    return jdbcTemplate.queryForList(
        """
        SELECT action, actor_kind, details ->> 'visitorEmail' AS email, details ->> 'ip' AS ip,
          details ->> 'userAgent' AS agent, details ->> 'blockReason' AS reason
        FROM audit_events WHERE details ->> 'visitorEmail' IS NOT NULL AND occurred_at >= ?
        ORDER BY occurred_at
        """,
        startedAt);
  }
}
