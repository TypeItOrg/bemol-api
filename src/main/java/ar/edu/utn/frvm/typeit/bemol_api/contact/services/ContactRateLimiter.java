package ar.edu.utn.frvm.typeit.bemol_api.contact.services;

import ar.edu.utn.frvm.typeit.bemol_api.contact.exceptions.ContactUnavailableException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ContactRateLimiter {
  private static final int MAXIMUM_PER_HOUR = 30;
  private static final DefaultRedisScript<Long> COUNT =
      new DefaultRedisScript<>(
          "local n = redis.call('INCR', KEYS[1]); if n == 1 then redis.call('EXPIRE', KEYS[1], 3600) end; return n",
          Long.class);

  private final StringRedisTemplate redis;

  // Shared by all visitors: account emails use the same SMTP quota.
  public void acquire() {
    final Long count = redis.execute(COUNT, List.of("bemol:contact:requests"));

    if (count == null || count > MAXIMUM_PER_HOUR) {
      throw new ContactUnavailableException();
    }
  }
}
