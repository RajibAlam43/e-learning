package com.gii.api.model.response;

import com.gii.common.enums.CollectionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CollectionDetailsResponse(
    UUID id,
    com.gii.common.dto.academic.ProgramSnapshot programRequirements,
    String title,
    String slug,
    CollectionType collectionType,
    String thumbnailUrl,
    String shortDescription,
    String description,
    List<String> outcomes,
    List<String> requirements,
    BigDecimal priceBdt,
    Instant publishedAt,
    Integer courseCount,
    List<String> instructorNames,
    List<InstructorSummaryResponse> instructors,
    List<InstructorSummaryResponse> featuredInstructors,
    List<CollectionCourseSummaryResponse> courses) {}
