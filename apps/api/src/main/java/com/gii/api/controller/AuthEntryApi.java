package com.gii.api.controller;

import com.gii.api.model.request.auth.AuthEntryRequest;
import com.gii.api.model.request.auth.CompleteAccountRequest;
import com.gii.api.service.auth.AuthEntryService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

public interface AuthEntryApi {
  @PostMapping("/public/auth/continue")
  @Operation(summary = "Continue with an email address or Bangladesh phone number")
  AuthEntryService.Entry start(
      @Valid @RequestBody AuthEntryRequest request, HttpServletRequest http);

  @GetMapping("/me/account-setup")
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Check required account setup")
  AuthEntryService.Setup setup(Authentication auth);

  @PostMapping("/me/account-setup")
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Finish verified account setup")
  AuthEntryService.Setup complete(
      @Valid @RequestBody CompleteAccountRequest request, Authentication auth);
}
