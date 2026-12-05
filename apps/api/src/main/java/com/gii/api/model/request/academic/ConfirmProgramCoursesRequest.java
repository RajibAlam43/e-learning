package com.gii.api.model.request.academic;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record ConfirmProgramCoursesRequest(
    @NotEmpty @Size(max = 50) List<@NotNull UUID> courseIds) {}
