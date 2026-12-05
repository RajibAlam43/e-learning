package com.gii.api.model.request.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CheckoutRequest(
    @Size(max = 50) List<@Valid CreateCheckoutOrderItemRequest> items,
    UUID semesterId,
    UUID programId,
    BigDecimal expectedTotal,
    Boolean agreedToTerms) {}
