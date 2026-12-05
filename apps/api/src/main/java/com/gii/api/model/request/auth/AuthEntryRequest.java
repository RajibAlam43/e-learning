package com.gii.api.model.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthEntryRequest(@NotBlank @Size(max = 254) String identifier) {}
