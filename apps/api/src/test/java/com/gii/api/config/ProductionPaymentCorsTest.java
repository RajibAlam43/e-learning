package com.gii.api.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.api.controller.PaymentApiController;
import com.gii.api.service.payment.InitiatePaymentService;
import com.gii.api.service.payment.OrderStatusService;
import com.gii.api.service.payment.PendingCartOrderService;
import com.gii.api.service.payment.ReceiptService;
import com.gii.api.service.payment.callback.BkashCallbackService;
import com.gii.api.service.payment.callback.SslcommerzCallbackService;
import com.gii.api.service.payment.webhook.PaymentWebhookService;
import com.gii.api.service.security.JwtAuthenticationFilter;
import com.gii.api.service.security.JwtService;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = ProductionPaymentCorsTest.Config.class)
@ActiveProfiles("prod")
@TestPropertySource(
    locations = "classpath:application-prod.properties",
    properties = "app.cors.allowed-origin-patterns=")
class ProductionPaymentCorsTest {
  @Autowired private WebApplicationContext context;
  @MockitoBean private JwtService jwt;
  @MockitoBean private PendingCartOrderService checkout;
  @MockitoBean private InitiatePaymentService initiate;
  @MockitoBean private SslcommerzCallbackService sslCallbacks;
  @MockitoBean private BkashCallbackService bkashCallbacks;
  @MockitoBean private PaymentWebhookService webhooks;
  @MockitoBean private OrderStatusService orderStatus;
  @MockitoBean private ReceiptService receipts;
  private MockMvc mvc;

  @Configuration(proxyBeanMethods = false)
  @EnableAspectJAutoProxy(proxyTargetClass = true)
  @EnableWebMvc
  @Import({SecurityConfig.class, JwtAuthenticationFilter.class, PaymentApiController.class})
  static class Config {}

  @BeforeEach
  void setup() {
    mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
  }

  @Test
  void usesProductionSecurityChainAndConfiguredProductionOrigins() {
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("prod");
    assertThat(context.containsBean("securityFilterChain")).isTrue();
    assertThat(context.containsBean("securityFilterChainLocal")).isFalse();
    assertThat(context.getEnvironment().getProperty("app.cors.allowed-origins"))
        .isEqualTo("https://globalislamicinstitute.com,https://www.globalislamicinstitute.com");
  }

  @ParameterizedTest
  @ValueSource(strings = {"success", "failed", "cancelled"})
  void liveGatewayPostReturnsReachPublicCallbacksAndRedirectToProduction(String outcome)
      throws Exception {
    final var id = UUID.randomUUID();
    mvc.perform(
            post("/payments/sslcommerz/{id}/{outcome}", id, outcome)
                .header(HttpHeaders.ORIGIN, "https://securepay.sslcommerz.com")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("tran_id", "production-cors-test"))
        .andExpect(status().isSeeOther())
        .andExpect(
            header()
                .string(
                    HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://securepay.sslcommerz.com"))
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
        .andExpect(
            header()
                .string(
                    HttpHeaders.LOCATION,
                    "https://globalislamicinstitute.com/payment/result?orderId="
                        + id
                        + "&status="
                        + outcome));
    final var parameters = Map.of("tran_id", "production-cors-test");
    switch (outcome) {
      case "success" -> verify(sslCallbacks).successRedirect(id, parameters);
      case "failed" -> verify(sslCallbacks).failedRedirect(id, parameters);
      case "cancelled" -> verify(sslCallbacks).cancelledRedirect(id, parameters);
      default -> throw new AssertionError("Unexpected callback outcome");
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"success", "failed", "cancelled"})
  void liveGatewayPreflightIsAllowedOnlyOnReturnRoutes(String outcome) throws Exception {
    mvc.perform(
            options("/payments/sslcommerz/{id}/{outcome}", UUID.randomUUID(), outcome)
                .header(HttpHeaders.ORIGIN, "https://securepay.sslcommerz.com")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
        .andExpect(status().isOk())
        .andExpect(
            header()
                .string(
                    HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://securepay.sslcommerz.com"))
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"https://globalislamicinstitute.com", "https://www.globalislamicinstitute.com"})
  void productionFrontendRetainsCredentialedApiCors(String origin) throws Exception {
    mvc.perform(
            options("/checkout/orders")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin))
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://securepay.sslcommerz.com",
        "https://untrusted.example",
        "https://stage.globalislamicinstitute.com"
      })
  void nonFrontendOriginsCannotCallProductionApi(String origin) throws Exception {
    mvc.perform(
            options("/checkout/orders")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
        .andExpect(status().isForbidden());
  }

  @Test
  void protectedProductionEndpointsStillRequireAuthentication() throws Exception {
    mvc.perform(
            get("/checkout/orders/{id}", UUID.randomUUID())
                .header(HttpHeaders.ORIGIN, "https://globalislamicinstitute.com"))
        .andExpect(status().isForbidden());
  }

  @Test
  void callbackValidationFailuresAreNotTurnedIntoSuccessRedirects() throws Exception {
    doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid transaction"))
        .when(sslCallbacks)
        .successRedirect(any(), any());
    mvc.perform(
            post("/payments/sslcommerz/{id}/success", UUID.randomUUID())
                .header(HttpHeaders.ORIGIN, "https://securepay.sslcommerz.com")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("tran_id", "invalid"))
        .andExpect(status().isBadRequest())
        .andExpect(header().doesNotExist(HttpHeaders.LOCATION));
  }
}
