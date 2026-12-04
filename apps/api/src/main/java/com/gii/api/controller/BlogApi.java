package com.gii.api.controller;

import com.gii.api.model.request.admin.CreateThumbnailUploadRequest;
import com.gii.api.model.request.content.BlogReviewRequest;
import com.gii.api.model.request.content.SaveBlogRequest;
import com.gii.api.model.response.admin.ThumbnailUploadResponse;
import com.gii.api.model.response.content.BlogPageResponse;
import com.gii.api.model.response.content.BlogPostResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Blog")
public interface BlogApi {
  @GetMapping("/public/blogs")
  @Operation(summary = "Browse published articles")
  ResponseEntity<BlogPageResponse> publicBlogs(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size);

  @GetMapping("/public/blogs/{slug}")
  @Operation(summary = "Read a published article")
  ResponseEntity<BlogPostResponse> publicBlog(@PathVariable String slug);

  @GetMapping("/editor/blogs")
  @Operation(summary = "List own articles, or all articles for admins")
  @PreAuthorize("hasAnyRole('INSTRUCTOR','TEACHER','ADMIN','SUPER_ADMIN')")
  ResponseEntity<BlogPageResponse> editorBlogs(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "12") int size,
      @RequestParam(defaultValue = "writing") String section,
      Authentication authentication);

  @GetMapping("/editor/blogs/{id}")
  @Operation(summary = "Read an editable article")
  @PreAuthorize("hasAnyRole('INSTRUCTOR','TEACHER','ADMIN','SUPER_ADMIN')")
  ResponseEntity<BlogPostResponse> editorBlog(@PathVariable UUID id, Authentication authentication);

  @PostMapping("/editor/blogs")
  @Operation(summary = "Create an article draft")
  @PreAuthorize("hasAnyRole('INSTRUCTOR','TEACHER','ADMIN','SUPER_ADMIN')")
  ResponseEntity<BlogPostResponse> createBlog(
      @Valid @RequestBody SaveBlogRequest request, Authentication authentication);

  @PutMapping("/editor/blogs/{id}")
  @Operation(summary = "Save a draft and unpublish any existing article")
  @PreAuthorize("hasAnyRole('INSTRUCTOR','TEACHER','ADMIN','SUPER_ADMIN')")
  ResponseEntity<BlogPostResponse> saveBlog(
      @PathVariable UUID id,
      @Valid @RequestBody SaveBlogRequest request,
      Authentication authentication);

  @PostMapping("/editor/blogs/{id}/{action:submit|approve|request-changes|unpublish}")
  @Operation(summary = "Submit, independently review or unpublish an article")
  @PreAuthorize("hasAnyRole('INSTRUCTOR','TEACHER','ADMIN','SUPER_ADMIN')")
  ResponseEntity<BlogPostResponse> reviewBlog(
      @PathVariable UUID id,
      @PathVariable String action,
      @Valid @RequestBody BlogReviewRequest request,
      Authentication authentication);

  @PostMapping("/editor/blogs/cover-upload")
  @Operation(summary = "Upload an article cover image")
  @PreAuthorize("hasAnyRole('INSTRUCTOR','TEACHER','ADMIN','SUPER_ADMIN')")
  ResponseEntity<ThumbnailUploadResponse> blogCover(
      @Valid @RequestBody CreateThumbnailUploadRequest request);
}
