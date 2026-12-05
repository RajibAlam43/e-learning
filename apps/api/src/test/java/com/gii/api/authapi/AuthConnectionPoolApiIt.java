package com.gii.api.authapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.api.service.auth.AuthEntryService;
import com.gii.api.service.util.TokenHashUtil;
import com.gii.common.dto.EmailJobMessage;
import com.gii.common.enums.UserStatus;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@TestPropertySource(
    properties = {
      "spring.datasource.hikari.maximum-pool-size=1",
      "spring.datasource.hikari.minimum-idle=1",
      "spring.datasource.hikari.connection-timeout=1000",
      "spring.flyway.url=${spring.datasource.url}",
      "spring.flyway.user=${spring.datasource.username}",
      "spring.flyway.password=${spring.datasource.password}"
    })
class AuthConnectionPoolApiIt extends AbstractAuthApiIntegrationTest {
  @Autowired private MockMvc mvc;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private AuthEntryService entry;

  @AfterEach
  void cleanup() {
    cleanAuthTables();
    jdbc.update("DELETE FROM auth_entry_limits");
  }

  @Test
  void continueAndPasswordLoginWorkWithOneConnection() throws Exception {
    final var user =
        user("Student", "one-connection@example.test", null, "Learning123", UserStatus.ACTIVE);
    user.setEmailVerifiedAt(Instant.now());
    userRepository.saveAndFlush(user);
    addRole(user, "STUDENT");
    mvc.perform(
            post("/public/auth/continue")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"one-connection@example.test\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nextStep").value("PASSWORD"));
    mvc.perform(
            post("/public/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"channel\":\"EMAIL\",\"identifier\":\"one-connection@example.test\","
                        + "\"password\":\"Learning123\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty());
    assertThat(refreshTokenRepository.count()).isEqualTo(1);
  }

  @Test
  void failedPasswordAttemptsStayRateLimitedWithOneConnection() throws Exception {
    for (int i = 0; i < 15; i++) {
      loginUnknownUser().andExpect(status().isUnauthorized());
    }
    loginUnknownUser().andExpect(status().isTooManyRequests());
    assertThat(attempts("password:unknown-pool@example.test")).isEqualTo(15);
  }

  @Test
  void failedOnboardingRollsBackAccountButKeepsRateLimitCounters() {
    doThrow(new IllegalStateException("Email unavailable"))
        .when(emailJobPublisherService)
        .publish(any(EmailJobMessage.class));
    assertThatThrownBy(() -> entry.start("new-pool@example.test", "pool-test"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Email unavailable");
    assertThat(userRepository.findByEmail("new-pool@example.test")).isEmpty();
    assertThat(verificationCodeRepository.count()).isZero();
    assertThat(attempts("entry-ip:pool-test")).isEqualTo(1);
    assertThat(attempts("entry-id:new-pool@example.test")).isEqualTo(1);
  }

  private org.springframework.test.web.servlet.ResultActions loginUnknownUser() throws Exception {
    return mvc.perform(
        post("/public/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                "{\"channel\":\"EMAIL\",\"identifier\":\"unknown-pool@example.test\","
                    + "\"password\":\"Learning123\"}"));
  }

  private Integer attempts(String bucket) {
    return jdbc.queryForObject(
        "SELECT attempts FROM auth_entry_limits WHERE bucket=?",
        Integer.class,
        TokenHashUtil.hash(bucket));
  }
}
