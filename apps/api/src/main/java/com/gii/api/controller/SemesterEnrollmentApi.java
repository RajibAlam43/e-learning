package com.gii.api.controller;

import com.gii.api.model.request.admin.RegisterSemesterCourseRequest;
import com.gii.api.model.request.admin.WithdrawProgramRegistrationRequest;
import com.gii.api.model.response.academic.SemesterCourseResponse;
import com.gii.api.model.response.academic.SemesterEnrollmentResponse;
import com.gii.api.model.response.academic.SemesterResponse;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@Tag(
    name = "Semester enrollment",
    description = "Institution-wide semester purchases and course selection")
public interface SemesterEnrollmentApi {
  @GetMapping("/public/semesters")
  @Operation(summary = "List semesters available for institution-wide enrollment")
  ResponseEntity<List<SemesterResponse>> availableSemesters();

  @GetMapping("/public/semesters/{semesterId}/courses")
  @Operation(summary = "Preview published cohorts and self-paced courses covered by a semester")
  ResponseEntity<List<SemesterCourseResponse>> semesterCatalogue(@PathVariable UUID semesterId);

  @GetMapping("/student/semesters")
  @PreAuthorize("hasRole('STUDENT')")
  @Operation(summary = "List your semester enrollments and saved course selections")
  ResponseEntity<List<SemesterEnrollmentResponse>> mySemesters(Authentication authentication);

  @PostMapping("/student/semesters/{semesterId}/orders")
  @PreAuthorize("hasRole('STUDENT')")
  @Operation(summary = "Create or reuse a semester enrollment checkout order")
  ResponseEntity<CheckoutOrderResponse> semesterOrder(
      @PathVariable UUID semesterId, Authentication authentication);

  @GetMapping("/student/semesters/{semesterId}/courses")
  @PreAuthorize("hasRole('STUDENT')")
  @Operation(summary = "List eligible courses and personalized registration availability")
  ResponseEntity<List<SemesterCourseResponse>> mySemesterCourses(
      @PathVariable UUID semesterId, Authentication authentication);

  @PostMapping("/student/semesters/{semesterId}/registrations")
  @PreAuthorize("hasRole('STUDENT')")
  @Operation(summary = "Select a course or replace its offering within the registration window")
  ResponseEntity<SemesterEnrollmentResponse> registerSemesterCourse(
      @PathVariable UUID semesterId,
      @Valid @RequestBody RegisterSemesterCourseRequest request,
      Authentication authentication);

  @DeleteMapping("/student/semesters/{semesterId}/registrations/{registrationId}")
  @PreAuthorize("hasRole('STUDENT')")
  @Operation(summary = "Withdraw a semester course during registration")
  ResponseEntity<SemesterEnrollmentResponse> withdrawSemesterCourse(
      @PathVariable UUID semesterId,
      @PathVariable UUID registrationId,
      Authentication authentication);

  @GetMapping("/admin/students/{userId}/semesters")
  @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
  @Operation(summary = "Read a student's semester enrollments and registration history")
  ResponseEntity<List<SemesterEnrollmentResponse>> studentSemesters(@PathVariable UUID userId);

  @GetMapping("/admin/students/{userId}/semesters/{semesterId}/courses")
  @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
  @Operation(summary = "List courses for an administrator's semester registration change")
  ResponseEntity<List<SemesterCourseResponse>> adminSemesterCourses(
      @PathVariable UUID userId, @PathVariable UUID semesterId);

  @PostMapping("/admin/students/{userId}/semesters/{semesterId}/registrations")
  @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
  @Operation(
      summary = "Make an audited semester course change, including after registration closes")
  ResponseEntity<SemesterEnrollmentResponse> adminRegisterSemesterCourse(
      @PathVariable UUID userId,
      @PathVariable UUID semesterId,
      @Valid @RequestBody RegisterSemesterCourseRequest request,
      Authentication authentication);

  @DeleteMapping("/admin/students/{userId}/semesters/{semesterId}/registrations/{registrationId}")
  @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
  @Operation(summary = "Withdraw a student's semester course with an audit reason")
  ResponseEntity<SemesterEnrollmentResponse> adminWithdrawSemesterCourse(
      @PathVariable UUID userId,
      @PathVariable UUID semesterId,
      @PathVariable UUID registrationId,
      @Valid @RequestBody WithdrawProgramRegistrationRequest request,
      Authentication authentication);
}
