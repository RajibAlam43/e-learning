package com.gii.api.model.request.academic;

import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record EnrollmentSelectionRequest(
    UUID programId,
    String semesterLabel,
    UUID semesterId,
    @Size(max = 40) List<UUID> courseTemplateIds,
    @Size(max = 40) List<UUID> expectedCourseIds) {}
