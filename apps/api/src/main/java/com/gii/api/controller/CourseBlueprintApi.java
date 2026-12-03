package com.gii.api.controller;

import com.gii.api.model.response.admin.CourseBlueprintResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Tag(name = "Course blueprints")
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
@RequestMapping("/admin/courses/{courseId}/blueprint")
public interface CourseBlueprintApi {
  @GetMapping
  @Operation(summary = "Read the shared blueprint, without modifying any offering")
  CourseBlueprintResponse get(@PathVariable UUID courseId);

  @PutMapping
  @Operation(
      summary = "Save an offering's details and curriculum as its blueprint for future offerings")
  CourseBlueprintResponse saveFromOffering(@PathVariable UUID courseId);
}
