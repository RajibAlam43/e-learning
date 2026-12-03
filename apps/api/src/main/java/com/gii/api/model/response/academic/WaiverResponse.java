package com.gii.api.model.response.academic;

import com.gii.common.enums.WaiverStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WaiverResponse(
    UUID id,
    UUID userId,
    String studentName,
    String studentContact,
    UUID courseTemplateId,
    String courseTitle,
    BigDecimal requestedCredits,
    BigDecimal currentCredits,
    String reason,
    boolean hasEvidence,
    WaiverStatus status,
    String reviewReason,
    String reviewerName,
    Instant reviewedAt,
    Instant createdAt,
    UUID achievementId,
    BigDecimal awardedCredits) {}
