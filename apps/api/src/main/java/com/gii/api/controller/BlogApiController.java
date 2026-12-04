package com.gii.api.controller;

import com.gii.api.model.request.admin.CreateThumbnailUploadRequest;
import com.gii.api.model.request.admin.ThumbnailOwnerType;
import com.gii.api.model.request.content.BlogReviewRequest;
import com.gii.api.model.request.content.SaveBlogRequest;
import com.gii.api.model.response.admin.ThumbnailUploadResponse;
import com.gii.api.model.response.content.BlogPageResponse;
import com.gii.api.model.response.content.BlogPostResponse;
import com.gii.api.service.admin.AdminThumbnailUploadService;
import com.gii.api.service.content.BlogService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
public class BlogApiController implements BlogApi {
  private final BlogService blogs;
  private final AdminThumbnailUploadService uploads;

  public ResponseEntity<BlogPageResponse> publicBlogs(int page, int size) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(blogs.list(true, page, size, "writing", null));
  }

  public ResponseEntity<BlogPostResponse> publicBlog(String slug) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(blogs.publicPost(slug));
  }

  public ResponseEntity<BlogPageResponse> editorBlogs(
      int page, int size, String section, Authentication a) {
    return ResponseEntity.ok(blogs.list(false, page, size, section, a));
  }

  public ResponseEntity<BlogPostResponse> editorBlog(UUID id, Authentication a) {
    return ResponseEntity.ok(blogs.get(id, a));
  }

  public ResponseEntity<BlogPostResponse> createBlog(SaveBlogRequest r, Authentication a) {
    return ResponseEntity.ok(blogs.save(null, r, a));
  }

  public ResponseEntity<BlogPostResponse> saveBlog(UUID id, SaveBlogRequest r, Authentication a) {
    return ResponseEntity.ok(blogs.save(id, r, a));
  }

  public ResponseEntity<BlogPostResponse> reviewBlog(
      UUID id, String action, BlogReviewRequest r, Authentication a) {
    return ResponseEntity.ok(blogs.action(id, action, r, a));
  }

  public ResponseEntity<ThumbnailUploadResponse> blogCover(CreateThumbnailUploadRequest r) {
    if (r.ownerType() != ThumbnailOwnerType.ARTICLE) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an article cover upload");
    }
    return ResponseEntity.ok(uploads.execute(r));
  }
}
