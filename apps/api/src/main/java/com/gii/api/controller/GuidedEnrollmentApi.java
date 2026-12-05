package com.gii.api.controller;

import com.gii.api.model.request.academic.GuidedEnrollmentRequest;
import com.gii.api.model.response.academic.GuidedEnrollmentResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@RequestMapping("/student/enrollment/guided")
@PreAuthorize("hasRole('STUDENT')")
public interface GuidedEnrollmentApi {
  @PostMapping("/preview")
  @Operation(
      summary = "Assign up to fifteen credits in curriculum order using an owned semester pass")
  GuidedEnrollmentResponse preview(
      @Valid @RequestBody GuidedEnrollmentRequest request, Authentication auth);

  @PostMapping("/confirm")
  @Operation(summary = "Enroll in the reviewed assignment while preserving existing registrations")
  GuidedEnrollmentResponse confirm(
      @Valid @RequestBody GuidedEnrollmentRequest request, Authentication auth);
}
