package com.gii.api.model.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompleteAccountRequest(@NotBlank @Size(max = 200) String fullName, String password) {}
