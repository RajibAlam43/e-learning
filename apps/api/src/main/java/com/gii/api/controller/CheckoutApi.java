package com.gii.api.controller;

import com.gii.api.model.request.payment.CheckoutRequest;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import com.gii.api.model.response.payment.CheckoutQuoteResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

public interface CheckoutApi {
  @PostMapping("/public/checkout/quote")
  @Operation(summary = "Price a checkout before sign-in, or personalize it for the current user")
  CheckoutQuoteResponse quote(@Valid @RequestBody CheckoutRequest request, Authentication auth);

  @PostMapping("/checkout/quote")
  @PreAuthorize("hasRole('STUDENT') or hasRole('ADMIN')")
  @Operation(summary = "Validate and price the authenticated customer's checkout")
  CheckoutQuoteResponse personalQuote(
      @Valid @RequestBody CheckoutRequest request, Authentication auth);

  @PostMapping("/checkout/confirm")
  @PreAuthorize("hasRole('STUDENT') or hasRole('ADMIN')")
  @Operation(summary = "Create the reviewed checkout order for one purchase mode")
  CheckoutOrderResponse create(@Valid @RequestBody CheckoutRequest request, Authentication auth);
}
