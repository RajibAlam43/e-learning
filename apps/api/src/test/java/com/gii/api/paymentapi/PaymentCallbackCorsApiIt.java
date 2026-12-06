package com.gii.api.paymentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.common.enums.OrderProvider;
import com.gii.common.enums.OrderStatus;
import com.gii.common.enums.PaymentEventType;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@TestPropertySource(
    properties = {
      "app.cors.allowed-origins=https://stage.globalislamicinstitute.com",
      "app.cors.allowed-origin-patterns="
    })
class PaymentCallbackCorsApiIt extends AbstractPaymentApiIntegrationTest {
  @Autowired private MockMvc mvc;

  @AfterEach
  void cleanup() {
    cleanupPaymentData();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://sandbox.sslcommerz.com",
        "https://sandbox-gw.sslcommerz.com",
        "https://securepay.sslcommerz.com"
      })
  void gatewayFormReturnsRedirectWithoutGrantingAccess(String origin) throws Exception {
    final var learner = user("Callback Learner", "cors-return@example.test");
    final var order =
        order(
            learner,
            OrderStatus.PENDING,
            OrderProvider.SSLCOMMERZ,
            "cors-return",
            BigDecimal.valueOf(1000));
    for (String outcome : new String[] {"success", "failed", "cancelled"}) {
      mvc.perform(
              post("/payments/sslcommerz/{orderId}/{outcome}", order.getId(), outcome)
                  .header(HttpHeaders.ORIGIN, origin)
                  .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                  .param("tran_id", "cors-return"))
          .andExpect(status().isSeeOther())
          .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin))
          .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
          .andExpect(header().exists(HttpHeaders.LOCATION));
    }
    assertThat(orderRepository.findById(order.getId()).orElseThrow().getStatus())
        .isEqualTo(OrderStatus.PENDING);
    assertThat(enrollmentRepository.count()).isZero();
    assertThat(paymentEventRepository.findByOrderId(order.getId()))
        .extracting(event -> event.getEventType())
        .contains(
            PaymentEventType.CALLBACK_SUCCESS_REDIRECT,
            PaymentEventType.CALLBACK_FAILED,
            PaymentEventType.CALLBACK_CANCELLED);
  }

  @ParameterizedTest
  @ValueSource(strings = {"https://sandbox.sslcommerz.com", "https://securepay.sslcommerz.com"})
  void gatewayReturnsStillRequireCallbackTransactionData(String origin) throws Exception {
    mvc.perform(
            post("/payments/sslcommerz/{orderId}/success", UUID.randomUUID())
                .header(HttpHeaders.ORIGIN, origin)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED))
        .andExpect(status().isBadRequest());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://sandbox.sslcommerz.com",
        "https://securepay.sslcommerz.com",
        "https://untrusted.example"
      })
  void gatewayOriginsCannotCallOrdinaryApiRoutes(String origin) throws Exception {
    mvc.perform(
            options("/checkout/confirm")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
        .andExpect(status().isForbidden());
  }

  @ParameterizedTest
  @ValueSource(strings = {"https://untrusted.example", "https://sslcommerz.com.untrusted.example"})
  void untrustedOriginsCannotCallPaymentReturnRoutes(String origin) throws Exception {
    mvc.perform(
            post("/payments/sslcommerz/{orderId}/success", UUID.randomUUID())
                .header(HttpHeaders.ORIGIN, origin)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("tran_id", "fake-transaction"))
        .andExpect(status().isForbidden());
  }
}
