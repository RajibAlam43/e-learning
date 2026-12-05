package com.gii.api.controller;

import com.gii.api.model.request.payment.CheckoutRequest;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import com.gii.api.model.response.payment.CheckoutQuoteResponse;
import com.gii.api.service.payment.CheckoutQuoteService;
import com.gii.api.service.payment.UnifiedCheckoutService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CheckoutApiController implements CheckoutApi {
  private final CheckoutQuoteService quotes;
  private final UnifiedCheckoutService checkout;

  public CheckoutQuoteResponse quote(CheckoutRequest request, Authentication auth) {
    return quotes.quote(request, auth);
  }

  public CheckoutQuoteResponse personalQuote(CheckoutRequest request, Authentication auth) {
    return quotes.quote(request, auth);
  }

  public CheckoutOrderResponse create(CheckoutRequest request, Authentication auth) {
    return checkout.create(request, auth);
  }
}
