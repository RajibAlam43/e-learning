package com.gii.api.model.request.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record SetCollectionCoursesRequest(@NotEmpty List<@Valid Item> items) {
  public record Item(
      @NotNull UUID courseId,
      @NotNull Integer position,
      Boolean isMandatory,
      @Size(max = 255) String termLabel,
      @jakarta.validation.constraints.Min(1) Integer curriculumSemester) {
    public Item(UUID courseId, Integer position, Boolean isMandatory, String termLabel) {
      this(courseId, position, isMandatory, termLabel, null);
    }

    // Pre-existing call sites (production and tests) construct this with three
    // arguments; keep that source-compatible instead of touching every caller.
    public Item(UUID courseId, Integer position, Boolean isMandatory) {
      this(courseId, position, isMandatory, null, null);
    }
  }
}
