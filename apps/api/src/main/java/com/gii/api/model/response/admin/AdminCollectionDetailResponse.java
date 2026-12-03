package com.gii.api.model.response.admin;

import com.gii.api.model.response.InstructorSummaryResponse;
import com.gii.common.enums.CollectionType;
import com.gii.common.enums.PublishStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record AdminCollectionDetailResponse(
    UUID collectionId,
    com.gii.common.dto.academic.ProgramSnapshot programRequirements,
    Integer accessDurationMonths,
    String title,
    String titleEn,
    String slug,
    CollectionType collectionType,
    String thumbnailObjectKey,
    String thumbnailUrl,
    String shortDescription,
    String shortDescriptionEn,
    String description,
    String descriptionEn,
    List<String> outcomes,
    List<String> outcomesEn,
    List<String> requirements,
    List<String> requirementsEn,
    BigDecimal priceBdt,
    List<InstructorSummaryResponse> featuredInstructors,
    PublishStatus status,
    Instant publishedAt,
    Instant createdAt,
    Instant updatedAt,
    List<AdminCollectionCourseResponse> courses) {}
