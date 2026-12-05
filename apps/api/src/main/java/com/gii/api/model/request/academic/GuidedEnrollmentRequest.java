package com.gii.api.model.request.academic;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record GuidedEnrollmentRequest(
    @NotNull UUID semesterId,
    @NotNull UUID programId,
    @Size(max = 50) List<UUID> expectedCourseIds,
    @Size(max = 50) List<UUID> selectedCourseIds) {
  public GuidedEnrollmentRequest(UUID semesterId, UUID programId, List<UUID> expectedCourseIds) {
    this(semesterId, programId, expectedCourseIds, null);
  }
}
