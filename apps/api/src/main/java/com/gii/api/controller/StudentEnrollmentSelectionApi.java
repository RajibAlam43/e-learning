package com.gii.api.controller;

import com.gii.api.model.request.academic.EnrollmentSelectionRequest;
import com.gii.api.model.response.academic.EnrollmentCatalogueResponse;
import com.gii.api.model.response.academic.EnrollmentSelectionResponse;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@Tag(name = "Student enrollment selection")
@PreAuthorize("hasRole('STUDENT')")
@RequestMapping("/student/enrollment")
public interface StudentEnrollmentSelectionApi {
  @GetMapping("/catalogue")
  @Operation(
      summary = "List program curriculum groups, courses and personalized batch availability")
  EnrollmentCatalogueResponse catalogue(Authentication auth);

  @PostMapping("/preview")
  @Operation(summary = "Choose a compatible set of batches for the selected course definitions")
  EnrollmentSelectionResponse preview(
      @Valid @RequestBody EnrollmentSelectionRequest request, Authentication auth);

  @PostMapping("/confirm")
  @Operation(summary = "Save semester selections or create checkout for the exact selected courses")
  CheckoutOrderResponse confirm(
      @Valid @RequestBody EnrollmentSelectionRequest request, Authentication auth);
}
