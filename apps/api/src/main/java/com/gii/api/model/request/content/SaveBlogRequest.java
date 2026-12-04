package com.gii.api.model.request.content;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record SaveBlogRequest(
    @NotBlank @Size(max = 250) String title,
    @Size(max = 250) String titleEn,
    @NotBlank @Size(max = 250) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
    @Size(max = 200) String authorName,
    @Size(max = 100) String topicTag,
    @Size(max = 1000) String excerpt,
    @Size(max = 1000) String excerptEn,
    @Size(max = 500) String coverObjectKey,
    @NotNull Map<String, Object> body,
    Map<String, Object> bodyEn,
    @PositiveOrZero Long revision) {}
