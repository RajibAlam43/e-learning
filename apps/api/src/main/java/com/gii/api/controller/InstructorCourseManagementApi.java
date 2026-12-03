package com.gii.api.controller;

import com.gii.api.model.request.instructor.InstructorCourseUpdateRequest;
import com.gii.api.model.response.CourseAnnouncementResponse;
import com.gii.api.model.response.PageResponse;
import com.gii.api.model.response.admin.AdminCourseDetailResponse;
import com.gii.api.model.response.instructor.InstructorCourseStudentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Instructor course management")
@RequestMapping("/instructor/courses/{courseId}")
@PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
public interface InstructorCourseManagementApi {
  @PatchMapping
  @Operation(summary = "Edit the teaching details and advertised totals of an assigned offering")
  AdminCourseDetailResponse update(
      @PathVariable UUID courseId,
      @RequestBody @Valid InstructorCourseUpdateRequest request,
      Authentication authentication);

  @GetMapping("/students")
  @Operation(summary = "Read enrolled students and progress for an assigned offering")
  PageResponse<InstructorCourseStudentResponse> students(
      @PathVariable UUID courseId,
      @RequestParam(defaultValue = "0") int page,
      Authentication authentication);

  @GetMapping("/announcements")
  @Operation(summary = "Read announcements for an assigned offering")
  PageResponse<CourseAnnouncementResponse> announcements(
      @PathVariable UUID courseId,
      @RequestParam(defaultValue = "0") int page,
      Authentication authentication);
}
