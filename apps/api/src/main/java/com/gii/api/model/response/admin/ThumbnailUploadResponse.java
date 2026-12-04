package com.gii.api.model.response.admin;

import java.time.Instant;
import lombok.Builder;

@Builder
public record ThumbnailUploadResponse(
    String objectKey,
    String publicUrl,
    String uploadUrl,
    String method,
    String contentType,
    long sizeBytes,
    Instant expiresAt) {}
