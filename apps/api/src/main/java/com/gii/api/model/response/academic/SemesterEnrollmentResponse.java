package com.gii.api.model.response.academic;

import com.gii.common.enums.EnrollmentStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SemesterEnrollmentResponse(
    UUID enrollmentId,
    SemesterResponse semester,
    EnrollmentStatus status,
    boolean active,
    java.math.BigDecimal creditLimit,
    int selectedCount,
    java.math.BigDecimal selectedCredits,
    java.math.BigDecimal remainingCredits,
    boolean canChangeSelections,
    Instant enrolledAt,
    UUID preferredProgramId,
    List<Registration> registrations) {
  public record Registration(
      UUID registrationId,
      UUID courseTemplateId,
      UUID courseId,
      String title,
      String slug,
      java.math.BigDecimal credits,
      String status,
      Instant registeredAt,
      Instant accessExpiresAt,
      Instant withdrawnAt,
      UUID registeredBy,
      UUID withdrawnBy,
      String withdrawalReason) {}
}
