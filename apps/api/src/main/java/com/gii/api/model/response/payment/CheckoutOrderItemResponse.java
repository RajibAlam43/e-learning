package com.gii.api.model.response.payment;

import com.gii.common.enums.OrderItemType;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CheckoutOrderItemResponse(
    OrderItemType itemType,
    UUID courseId,
    UUID collectionId,
    UUID semesterId,
    String courseName,
    String courseSlug,
    String courseThumbnailUrl,

    // Pricing
    BigDecimal originalPrice,
    BigDecimal discountAmount,
    BigDecimal finalPrice, // originalPrice - discountAmount

    // Discount reason (if any)
    String discountReason // e.g., "PROMOTIONAL_CODE", "BULK_PURCHASE", "EARLY_BIRD"
    ) {}
