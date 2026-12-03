package com.gii.api.controller;

import com.gii.api.model.response.admin.CourseBlueprintResponse;
import com.gii.api.service.admin.AdminCourseManagementService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CourseBlueprintApiController implements CourseBlueprintApi {
  private final AdminCourseManagementService courses;

  @Override
  public CourseBlueprintResponse get(UUID courseId) {
    return courses.blueprint(courseId);
  }

  @Override
  public CourseBlueprintResponse saveFromOffering(UUID courseId) {
    return courses.updateBlueprint(courseId);
  }
}
