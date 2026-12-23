package ar.edu.utn.frvm.typeit.bemol_api.common.mail;

import org.jspecify.annotations.Nullable;

/** Who asked for a message without having an account, and from where. */
public record MailVisitor(String email, String ip, @Nullable String userAgent) {
  private static final int MAX_USER_AGENT_LENGTH = 300;

  public MailVisitor {
    if (userAgent != null && userAgent.length() > MAX_USER_AGENT_LENGTH) {
      userAgent = userAgent.substring(0, MAX_USER_AGENT_LENGTH);
    }
  }
}
