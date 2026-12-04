package com.gii.api.model.response.admin;

import java.time.Instant;
import lombok.Builder;

@Builder
public record LessonVideoUploadStatusResponse(
    String uploadId, String filename, String status, Instant expiresAt) {}
