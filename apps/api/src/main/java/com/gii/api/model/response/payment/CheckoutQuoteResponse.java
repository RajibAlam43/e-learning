package com.gii.api.model.response.payment;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CheckoutQuoteResponse(
    List<QuoteItem> items,
    BigDecimal subtotal,
    BigDecimal totalDiscount,
    BigDecimal totalAmount,
    String currency,
    boolean personalized,
    List<String> errors) {
  public record QuoteItem(
      String itemType,
      UUID id,
      String title,
      String slug,
      String thumbnailUrl,
      BigDecimal originalPrice,
      BigDecimal discountAmount,
      BigDecimal finalPrice,
      String discountReason,
      String error,
      String accessUrl,
      BigDecimal creditLimit,
      com.gii.common.service.payment.CourseCoverageService.Coverage coverage) {
    public QuoteItem(
        String itemType,
        UUID id,
        String title,
        String slug,
        String thumbnailUrl,
        BigDecimal originalPrice,
        BigDecimal discountAmount,
        BigDecimal finalPrice,
        String discountReason,
        String error,
        String accessUrl,
        BigDecimal creditLimit) {
      this(
          itemType,
          id,
          title,
          slug,
          thumbnailUrl,
          originalPrice,
          discountAmount,
          finalPrice,
          discountReason,
          error,
          accessUrl,
          creditLimit,
          null);
    }
  }
}
