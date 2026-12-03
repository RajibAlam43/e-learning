package com.gii.api.model.request.admin;

import com.gii.common.enums.CollectionType;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record UpdateCollectionRequest(
    String title,
    String titleEn,
    String slug,
    CollectionType collectionType,
    String thumbnailObjectKey,
    String shortDescription,
    String shortDescriptionEn,
    String description,
    String descriptionEn,
    List<String> outcomes,
    List<String> outcomesEn,
    List<String> requirements,
    List<String> requirementsEn,
    @DecimalMin("0.0") BigDecimal priceBdt,
    List<UUID> featuredInstructorIds) {}
