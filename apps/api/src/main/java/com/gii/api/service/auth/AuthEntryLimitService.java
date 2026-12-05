package com.gii.api.service.auth;

import com.gii.api.exception.TooManyRequestsApiException;
import com.gii.api.service.util.TokenHashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthEntryLimitService {
  private final JdbcTemplate jdbc;

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void check(String value, int limit) {
    Integer count =
        jdbc.queryForObject(
            """
            INSERT INTO auth_entry_limits(bucket, window_start, attempts) VALUES (?, now(), 1)
            ON CONFLICT (bucket) DO UPDATE SET
              attempts = CASE WHEN auth_entry_limits.window_start < now() - interval '1 minute'
                THEN 1 ELSE auth_entry_limits.attempts + 1 END,
              window_start = CASE WHEN auth_entry_limits.window_start < now() - interval '1 minute'
                THEN now() ELSE auth_entry_limits.window_start END RETURNING attempts
            """,
            Integer.class,
            TokenHashUtil.hash(value));
    if (count != null && count > limit) {
      throw new TooManyRequestsApiException(
          "Too many attempts. Please wait a minute and try again.");
    }
  }
}
