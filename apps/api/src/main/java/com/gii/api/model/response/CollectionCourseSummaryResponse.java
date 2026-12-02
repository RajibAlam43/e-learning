package com.gii.api.model.response;

import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CollectionCourseSummaryResponse(
    UUID id,
    String title,
    String slug,
    String thumbnailUrl,
    Integer position,
    Boolean isMandatory,
    UUID courseTemplateId,
    Integer credits,
    Boolean available,
    String termLabel,
    List<String> prerequisiteTitles) {}
