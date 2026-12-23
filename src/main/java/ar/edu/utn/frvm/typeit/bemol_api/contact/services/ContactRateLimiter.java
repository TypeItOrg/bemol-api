package ar.edu.utn.frvm.typeit.bemol_api.contact.services;

import ar.edu.utn.frvm.typeit.bemol_api.common.mail.MailVisitor;
import ar.edu.utn.frvm.typeit.bemol_api.contact.exceptions.ContactUnavailableException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ContactRateLimiter {
  private static final String MAXIMUM_PER_NETWORK_AND_DAY = "3";
  private static final String MAXIMUM_AUDITED_PER_NETWORK_AND_DAY = "20";
  // Shared by all visitors: account emails use the same SMTP quota.
  private static final String MAXIMUM_PER_HOUR = "10";
  private static final int IPV6_NETWORK_BYTES = 8;

  private static final DefaultRedisScript<String> DECIDE =
      new DefaultRedisScript<>(
          """
          local attempts = redis.call('INCR', KEYS[1])
          if attempts == 1 then redis.call('EXPIRE', KEYS[1], 86400) end
          if attempts > tonumber(ARGV[2]) then return 'NETWORK_FLOOD' end
          if attempts > tonumber(ARGV[1]) then return 'NETWORK_LIMIT' end
          if redis.call('EXISTS', KEYS[2]) == 1 then return 'REPEATED_EMAIL' end
          local total = redis.call('INCR', KEYS[3])
          if total == 1 then redis.call('EXPIRE', KEYS[3], 3600) end
          if total > tonumber(ARGV[3]) then return 'GLOBAL_LIMIT' end
          redis.call('SET', KEYS[2], '1', 'EX', 86400)
          return 'ALLOWED'
          """,
          String.class);

  private static final DefaultRedisScript<Long> RELEASE =
      new DefaultRedisScript<>(
          """
          redis.call('DEL', KEYS[2])
          if redis.call('EXISTS', KEYS[1]) == 1 then return redis.call('DECR', KEYS[1]) end
          return 0
          """,
          Long.class);

  private final StringRedisTemplate redis;

  public ContactDecision decide(final MailVisitor visitor) {
    final String decision =
        redis.execute(
            DECIDE,
            List.of(networkKey(visitor), emailKey(visitor), "bemol:contact:requests"),
            MAXIMUM_PER_NETWORK_AND_DAY,
            MAXIMUM_AUDITED_PER_NETWORK_AND_DAY,
            MAXIMUM_PER_HOUR);

    if (decision == null) {
      throw new ContactUnavailableException();
    }
    return ContactDecision.valueOf(decision);
  }

  /** The message never left: the visitor may try again. */
  public void release(final MailVisitor visitor) {
    redis.execute(RELEASE, List.of(networkKey(visitor), emailKey(visitor)));
  }

  private static String emailKey(final MailVisitor visitor) {
    return "bemol:contact:email:" + visitor.email().toLowerCase(Locale.ROOT);
  }

  private static String networkKey(final MailVisitor visitor) {
    return "bemol:contact:network:" + networkOf(visitor.ip());
  }

  // One IPv6 connection owns a whole /64 and can change address at will.
  private static String networkOf(final String ip) {
    try {
      final InetAddress address = InetAddress.getByName(ip);
      if (address instanceof Inet6Address) {
        return HexFormat.of().formatHex(address.getAddress(), 0, IPV6_NETWORK_BYTES);
      }
      return address.getHostAddress();
    } catch (final UnknownHostException exception) {
      return ip;
    }
  }
}
