package com.gii.api.controller;

import com.gii.api.model.request.auth.AuthEntryRequest;
import com.gii.api.model.request.auth.CompleteAccountRequest;
import com.gii.api.service.auth.AuthEntryService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AuthEntryApiController implements AuthEntryApi {
  private final AuthEntryService service;

  public AuthEntryService.Entry start(AuthEntryRequest request, HttpServletRequest http) {
    return service.start(request.identifier(), http.getRemoteAddr());
  }

  public AuthEntryService.Setup setup(Authentication auth) {
    return service.setup(auth);
  }

  public AuthEntryService.Setup complete(CompleteAccountRequest request, Authentication auth) {
    return service.complete(request, auth);
  }
}
