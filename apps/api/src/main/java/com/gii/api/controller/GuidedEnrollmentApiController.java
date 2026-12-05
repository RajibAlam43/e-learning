package com.gii.api.controller;

import com.gii.api.model.request.academic.GuidedEnrollmentRequest;
import com.gii.api.model.response.academic.GuidedEnrollmentResponse;
import com.gii.api.service.academic.GuidedEnrollmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class GuidedEnrollmentApiController implements GuidedEnrollmentApi {
  private final GuidedEnrollmentService service;

  public GuidedEnrollmentResponse preview(GuidedEnrollmentRequest request, Authentication auth) {
    return service.preview(request, auth);
  }

  public GuidedEnrollmentResponse confirm(GuidedEnrollmentRequest request, Authentication auth) {
    return service.confirm(request, auth);
  }
}
