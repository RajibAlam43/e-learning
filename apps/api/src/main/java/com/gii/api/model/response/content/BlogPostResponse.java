package com.gii.api.model.response.content;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@lombok.Builder
public record BlogPostResponse(
    UUID id,
    String title,
    String titleEn,
    String slug,
    String excerpt,
    String excerptEn,
    String coverObjectKey,
    String coverUrl,
    Map<String, Object> body,
    Map<String, Object> bodyEn,
    String status,
    UUID authorId,
    String authorName,
    String topicTag,
    UUID lastEditorId,
    UUID submitterId,
    UUID reviewerId,
    String reviewNote,
    Instant publishedAt,
    Instant updatedAt,
    long revision) {}
