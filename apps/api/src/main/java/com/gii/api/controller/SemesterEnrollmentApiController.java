package com.gii.api.controller;

import com.gii.api.model.request.admin.RegisterSemesterCourseRequest;
import com.gii.api.model.request.admin.WithdrawProgramRegistrationRequest;
import com.gii.api.model.response.academic.SemesterCourseResponse;
import com.gii.api.model.response.academic.SemesterEnrollmentResponse;
import com.gii.api.model.response.academic.SemesterResponse;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import com.gii.api.service.academic.SemesterEnrollmentService;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.payment.SemesterCheckoutService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SemesterEnrollmentApiController implements SemesterEnrollmentApi {
  private final SemesterEnrollmentService semesters;
  private final SemesterCheckoutService checkout;
  private final CurrentUserService users;

  @Override
  public ResponseEntity<List<SemesterResponse>> availableSemesters() {
    return ResponseEntity.ok(semesters.publicSemesters());
  }

  @Override
  public ResponseEntity<List<SemesterCourseResponse>> semesterCatalogue(UUID semesterId) {
    return ResponseEntity.ok(semesters.availableCourses(null, semesterId));
  }

  @Override
  public ResponseEntity<List<SemesterEnrollmentResponse>> mySemesters(Authentication auth) {
    return ResponseEntity.ok(semesters.list(users.getCurrentUserId(auth)));
  }

  @Override
  public ResponseEntity<CheckoutOrderResponse> semesterOrder(UUID semesterId, Authentication auth) {
    return ResponseEntity.ok(checkout.create(semesterId, auth));
  }

  @Override
  public ResponseEntity<List<SemesterCourseResponse>> mySemesterCourses(
      UUID semesterId, Authentication auth) {
    return ResponseEntity.ok(semesters.availableCourses(users.getCurrentUserId(auth), semesterId));
  }

  @Override
  public ResponseEntity<SemesterEnrollmentResponse> registerSemesterCourse(
      UUID semesterId, RegisterSemesterCourseRequest request, Authentication auth) {
    UUID user = users.getCurrentUserId(auth);
    return ResponseEntity.ok(
        semesters.register(user, semesterId, request.courseId(), user, false, null));
  }

  @Override
  public ResponseEntity<SemesterEnrollmentResponse> withdrawSemesterCourse(
      UUID semesterId, UUID registrationId, Authentication auth) {
    UUID user = users.getCurrentUserId(auth);
    return ResponseEntity.ok(
        semesters.withdraw(user, semesterId, registrationId, user, false, null));
  }

  @Override
  public ResponseEntity<List<SemesterEnrollmentResponse>> studentSemesters(UUID userId) {
    return ResponseEntity.ok(semesters.list(userId));
  }

  @Override
  public ResponseEntity<List<SemesterCourseResponse>> adminSemesterCourses(
      UUID userId, UUID semesterId) {
    return ResponseEntity.ok(semesters.availableCourses(userId, semesterId, true));
  }

  @Override
  public ResponseEntity<SemesterEnrollmentResponse> adminRegisterSemesterCourse(
      UUID userId, UUID semesterId, RegisterSemesterCourseRequest request, Authentication auth) {
    return ResponseEntity.ok(
        semesters.register(
            userId,
            semesterId,
            request.courseId(),
            users.getCurrentUserId(auth),
            true,
            request.reason()));
  }

  @Override
  public ResponseEntity<SemesterEnrollmentResponse> adminWithdrawSemesterCourse(
      UUID userId,
      UUID semesterId,
      UUID registrationId,
      WithdrawProgramRegistrationRequest request,
      Authentication auth) {
    return ResponseEntity.ok(
        semesters.withdraw(
            userId,
            semesterId,
            registrationId,
            users.getCurrentUserId(auth),
            true,
            request.reason()));
  }
}
