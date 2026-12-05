package com.gii.api.controller;

import com.gii.api.model.request.academic.EnrollmentSelectionRequest;
import com.gii.api.model.response.academic.EnrollmentCatalogueResponse;
import com.gii.api.model.response.academic.EnrollmentSelectionResponse;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import com.gii.api.service.academic.StudentEnrollmentSelectionService;
import com.gii.api.service.enrollment.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class StudentEnrollmentSelectionApiController implements StudentEnrollmentSelectionApi {
  private final StudentEnrollmentSelectionService service;
  private final CurrentUserService users;

  @Override
  public EnrollmentCatalogueResponse catalogue(Authentication auth) {
    return service.catalogue(users.getCurrentUserId(auth));
  }

  @Override
  public EnrollmentSelectionResponse preview(
      EnrollmentSelectionRequest request, Authentication auth) {
    return service.preview(users.getCurrentUserId(auth), request);
  }

  @Override
  public CheckoutOrderResponse confirm(EnrollmentSelectionRequest request, Authentication auth) {
    return service.confirm(request, auth);
  }
}
