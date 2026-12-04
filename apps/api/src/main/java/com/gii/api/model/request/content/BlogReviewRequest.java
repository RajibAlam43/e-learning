package com.gii.api.model.request.content;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record BlogReviewRequest(
    @NotNull @PositiveOrZero Long revision, @Size(max = 2000) String note) {}
