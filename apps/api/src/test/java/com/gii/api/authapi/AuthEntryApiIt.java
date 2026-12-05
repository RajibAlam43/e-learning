package com.gii.api.authapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.common.dto.EmailJobMessage;
import com.gii.common.enums.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

class AuthEntryApiIt extends AbstractAuthApiIntegrationTest {
  @Autowired private MockMvc mvc;
  @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
  private final ObjectMapper json = new ObjectMapper();

  @AfterEach
  void cleanup() {
    cleanAuthTables();
    jdbc.update("DELETE FROM auth_entry_limits");
  }

  @Test
  void verifiesBeforeCollectingNameAndPasswordAndThenSupportsNormalLogin() throws Exception {
    start("new-entry@example.test")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nextStep").value("VERIFY"));
    var message = ArgumentCaptor.forClass(EmailJobMessage.class);
    verify(emailJobPublisherService).publish(message.capture());
    var user = userRepository.findByEmail("new-entry@example.test").orElseThrow();
    assertThat(user.getFullName()).isEmpty();
    assertThat(user.getPasswordHash()).isNull();
    call(
            "/public/auth/verify-code",
            Map.of(
                "channel",
                "EMAIL",
                "identifier",
                user.getEmail(),
                "purpose",
                "EMAIL_VERIFICATION",
                "code",
                message.getValue().verificationCode()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty());
    mvc.perform(
            post("/me/account-setup")
                .with(
                    authentication(
                        new UsernamePasswordAuthenticationToken(
                            user.getId(),
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_STUDENT")))))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("fullName", "New Student"))))
        .andExpect(status().is(422));
    mvc.perform(
            post("/me/account-setup")
                .with(
                    authentication(
                        new UsernamePasswordAuthenticationToken(
                            user.getId(),
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_STUDENT")))))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("fullName", "New Student", "password", "Learning123"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.complete").value(true));
    call(
            "/public/auth/login",
            Map.of("channel", "EMAIL", "identifier", user.getEmail(), "password", "Learning123"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  @Test
  void existingVerifiedAccountUsesPasswordAndEntryLookupIsRateLimited() throws Exception {
    var user =
        user("Student", "existing-entry@example.test", null, "Learning123", UserStatus.ACTIVE);
    user.setEmailVerifiedAt(Instant.now());
    userRepository.saveAndFlush(user);
    start(user.getEmail())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nextStep").value("PASSWORD"));
    verifyNoInteractions(emailJobPublisherService);
    for (int i = 0; i < 9; i++) {
      start(user.getEmail()).andExpect(status().isOk());
    }
    start(user.getEmail()).andExpect(status().isTooManyRequests());
  }

  @Test
  void incorrectCodeAttemptsPersistAndExhaustTheChallenge() throws Exception {
    start("attempts-entry@example.test").andExpect(status().isOk());
    var message = ArgumentCaptor.forClass(EmailJobMessage.class);
    verify(emailJobPublisherService).publish(message.capture());
    var user = userRepository.findByEmail("attempts-entry@example.test").orElseThrow();
    String actual = message.getValue().verificationCode();
    String wrong = actual.equals("000000") ? "111111" : "000000";
    for (int i = 0; i < 3; i++) {
      call(
              "/public/auth/verify-code",
              Map.of(
                  "channel",
                  "EMAIL",
                  "identifier",
                  user.getEmail(),
                  "purpose",
                  "EMAIL_VERIFICATION",
                  "code",
                  wrong))
          .andExpect(status().isBadRequest());
    }
    assertThat(verificationCodeRepository.findAll().getFirst().getAttemptCount()).isEqualTo(3);
    call(
            "/public/auth/verify-code",
            Map.of(
                "channel",
                "EMAIL",
                "identifier",
                user.getEmail(),
                "purpose",
                "EMAIL_VERIFICATION",
                "code",
                actual))
        .andExpect(status().isBadRequest());
  }

  @Test
  void acceptsBanglaPhoneDigitsAndNormalizesTheIdentifier() throws Exception {
    start("০১৭১১২২৩৩৪৪")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.channel").value("PHONE"))
        .andExpect(jsonPath("$.identifier").value("+8801711223344"));
  }

  private org.springframework.test.web.servlet.ResultActions start(String identifier)
      throws Exception {
    return call("/public/auth/continue", Map.of("identifier", identifier));
  }

  private org.springframework.test.web.servlet.ResultActions call(String path, Object body)
      throws Exception {
    return mvc.perform(
        post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
  }
}
