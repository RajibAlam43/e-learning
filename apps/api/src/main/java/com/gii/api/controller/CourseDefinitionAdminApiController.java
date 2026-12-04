package com.gii.api.controller;

import com.gii.api.model.request.admin.CreateBlueprintRequest;
import com.gii.api.model.request.admin.RepeatCourseRequest;
import com.gii.api.model.request.admin.UpdateCourseRequest;
import com.gii.api.model.response.admin.AdminCourseDetailResponse;
import com.gii.api.service.admin.AdminCourseManagementService;
import com.gii.api.service.admin.CourseBlueprintManagementService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CourseDefinitionAdminApiController implements CourseDefinitionAdminApi {
  private final CourseBlueprintManagementService blueprints;
  private final AdminCourseManagementService courses;

  public List<AdminCourseDetailResponse> list() {
    return blueprints.list();
  }

  public AdminCourseDetailResponse create(CreateBlueprintRequest r, Authentication a) {
    return blueprints.create(r, a);
  }

  public AdminCourseDetailResponse get(UUID id) {
    return courses.describeBlueprint(id);
  }

  public AdminCourseDetailResponse update(UUID id, UpdateCourseRequest r) {
    return blueprints.update(id, r);
  }

  public void publish(UUID id) {
    blueprints.publish(id, true);
  }

  public void unpublish(UUID id) {
    blueprints.publish(id, false);
  }

  public List<AdminCourseDetailResponse> offerings(UUID id) {
    return courses.listOfferings(id);
  }

  public AdminCourseDetailResponse offering(UUID id, RepeatCourseRequest r, Authentication a) {
    return courses.createOffering(id, r, a);
  }
}
