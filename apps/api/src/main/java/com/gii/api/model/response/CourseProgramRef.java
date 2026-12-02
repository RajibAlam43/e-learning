package com.gii.api.model.response;

import java.util.UUID;
import lombok.Builder;

/** The minimal program (collection) identity shown on a course card or details page. */
@Builder
public record CourseProgramRef(UUID id, String title, String slug) {}
