package com.gii.api.controller;

import com.gii.api.model.request.admin.CreateBlueprintRequest;
import com.gii.api.model.request.admin.RepeatCourseRequest;
import com.gii.api.model.request.admin.UpdateCourseRequest;
import com.gii.api.model.response.admin.AdminCourseDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@Tag(name = "Course definitions")
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
@RequestMapping("/admin/course-blueprints")
public interface CourseDefinitionAdminApi {
  @GetMapping
  @Operation(
      summary = "List course definitions, with the direct learning course for self-paced courses")
  List<AdminCourseDetailResponse> list();

  @PostMapping
  @Operation(
      summary =
          "Create a blueprint; self-paced courses also receive one automatic learning offering")
  AdminCourseDetailResponse create(
      @Valid @RequestBody CreateBlueprintRequest request, Authentication authentication);

  @GetMapping("/{id}")
  @Operation(summary = "Read a course blueprint")
  AdminCourseDetailResponse get(@PathVariable UUID id);

  @PatchMapping("/{id}")
  @Operation(summary = "Edit a blueprint without changing existing offerings")
  AdminCourseDetailResponse update(
      @PathVariable UUID id, @Valid @RequestBody UpdateCourseRequest request);

  @PostMapping("/{id}/publish")
  @Operation(summary = "Publish the course definition independently of its offerings")
  void publish(@PathVariable UUID id);

  @PostMapping("/{id}/unpublish")
  @Operation(summary = "Unpublish a course definition")
  void unpublish(@PathVariable UUID id);

  @GetMapping("/{id}/offerings")
  @Operation(summary = "List independent offerings of a blueprint")
  List<AdminCourseDetailResponse> offerings(@PathVariable UUID id);

  @PostMapping("/{id}/offerings")
  @Operation(
      summary =
          "Create an independent cohort offering from a blueprint, "
              + "another offering or empty content")
  AdminCourseDetailResponse offering(
      @PathVariable UUID id,
      @Valid @RequestBody RepeatCourseRequest request,
      Authentication authentication);
}
