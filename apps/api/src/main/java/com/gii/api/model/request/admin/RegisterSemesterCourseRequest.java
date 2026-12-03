package com.gii.api.model.request.admin;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record RegisterSemesterCourseRequest(
    @NotNull UUID courseId, @Size(max = 2000) String reason) {}
