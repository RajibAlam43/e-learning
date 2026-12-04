package com.gii.api.model.response.content;

import java.util.List;

@lombok.Builder
public record BlogPageResponse(
    List<BlogPostResponse> content, int totalPages, long totalElements) {}
