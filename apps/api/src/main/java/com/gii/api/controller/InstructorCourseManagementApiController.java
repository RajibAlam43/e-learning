package com.gii.api.controller;

import com.gii.api.model.request.instructor.InstructorCourseUpdateRequest;
import com.gii.api.model.response.CourseAnnouncementResponse;
import com.gii.api.model.response.PageResponse;
import com.gii.api.model.response.admin.AdminCourseDetailResponse;
import com.gii.api.model.response.instructor.InstructorCourseStudentResponse;
import com.gii.api.service.admin.AdminCourseManagementService;
import com.gii.api.service.instructor.InstructorCourseManagementService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class InstructorCourseManagementApiController implements InstructorCourseManagementApi {
  private final AdminCourseManagementService courses;
  private final InstructorCourseManagementService management;

  @Override
  public AdminCourseDetailResponse update(
      UUID courseId, InstructorCourseUpdateRequest request, Authentication authentication) {
    return courses.update(courseId, request.toAdminRequest());
  }

  @Override
  public PageResponse<InstructorCourseStudentResponse> students(
      UUID courseId, int page, Authentication authentication) {
    return management.students(courseId, page);
  }

  @Override
  public PageResponse<CourseAnnouncementResponse> announcements(
      UUID courseId, int page, Authentication authentication) {
    return management.announcements(courseId, page);
  }
}
