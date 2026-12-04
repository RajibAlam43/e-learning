package com.gii.api.service.content;

import com.gii.api.model.request.content.BlogReviewRequest;
import com.gii.api.model.request.content.SaveBlogRequest;
import com.gii.api.model.response.content.BlogPageResponse;
import com.gii.api.model.response.content.BlogPostResponse;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.content.BlogPost;
import com.gii.common.repository.content.BlogPostRepository;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class BlogService {
  private final BlogPostRepository posts;
  private final CurrentUserService current;
  private final ArticleDocumentService documents;
  private final AssetUrlService assets;
  private final LocalizedContentService localized;

  @Transactional(readOnly = true)
  public BlogPageResponse list(
      boolean published, int page, int size, String section, Authentication auth) {
    var paging =
        PageRequest.of(
            Math.max(0, page),
            Math.max(1, Math.min(size, 24)),
            Sort.by(Sort.Direction.DESC, published ? "publishedAt" : "updatedAt")
                .and(Sort.by("id")));
    boolean review = "approvals".equals(section);
    var result =
        review
            ? (admin(auth)
                ? posts.findByStatus("PENDING_REVIEW", paging)
                : posts.findByAuthorIdAndStatus(
                    current.getCurrentUserId(auth), "PENDING_REVIEW", paging))
            : published
                ? posts.findByStatus("PUBLISHED", paging)
                : admin(auth)
                    ? posts.findAll(paging)
                    : posts.findByAuthorId(current.getCurrentUserId(auth), paging);
    return new BlogPageResponse(
        result.getContent().stream().map(p -> response(p, false, !published)).toList(),
        result.getTotalPages(),
        result.getTotalElements());
  }

  @Transactional(readOnly = true)
  public BlogPostResponse publicPost(String slug) {
    return response(
        posts
            .findBySlugAndStatus(slug, "PUBLISHED")
            .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Article not found")),
        true,
        false);
  }

  @Transactional(readOnly = true)
  public BlogPostResponse get(UUID id, Authentication auth) {
    var p = posts.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Article not found"));
    access(p, auth);
    return response(p, true, true);
  }

  public BlogPostResponse save(UUID id, SaveBlogRequest r, Authentication auth) {
    var user = current.getCurrentUser(auth);
    var p =
        id == null
            ? BlogPost.builder().author(user).status("DRAFT").build()
            : locked(id, r.revision());
    access(p, auth);
    if (id == null ? posts.existsBySlug(r.slug()) : posts.existsBySlugAndIdNot(r.slug(), id)) {
      throw error(HttpStatus.CONFLICT, "This article URL is already in use");
    }
    documents.validate(r.body(), false);
    if (r.bodyEn() != null) {
      documents.validate(r.bodyEn(), false);
    }
    p.setAuthorName(clean(r.authorName()));
    p.setTopicTag(clean(r.topicTag()));
    p.setTitle(r.title().trim());
    p.setTitleEn(clean(r.titleEn()));
    p.setSlug(r.slug());
    p.setExcerpt(clean(r.excerpt()));
    p.setExcerptEn(clean(r.excerptEn()));
    p.setCoverObjectKey(assets.normalizeThumbnailKey(r.coverObjectKey(), "articles"));
    p.setBody(r.body());
    p.setBodyEn(r.bodyEn());
    p.setLastEditor(user);
    p.setStatus("DRAFT");
    p.setSubmitter(null);
    p.setReviewer(null);
    p.setReviewNote(null);
    p.setReviewedAt(null);
    p.setPublishedAt(null);
    return response(posts.saveAndFlush(p), true, true);
  }

  public BlogPostResponse action(UUID id, String action, BlogReviewRequest r, Authentication auth) {
    var p = locked(id, r.revision());
    access(p, auth);
    var actor = current.getCurrentUser(auth);
    if ("submit".equals(action)) {
      if ("PUBLISHED".equals(p.getStatus()) || "PENDING_REVIEW".equals(p.getStatus())) {
        throw error(HttpStatus.CONFLICT, "Save a draft before submitting");
      }
      documents.validate(p.getBody(), true);
      if (p.getBodyEn() != null) {
        documents.validate(p.getBodyEn(), true);
      }
      if (p.getCoverObjectKey() == null) {
        throw error(HttpStatus.BAD_REQUEST, "Add a cover image before submitting");
      }
      if (p.getBodyEn() != null && p.getTitleEn() == null) {
        throw error(HttpStatus.BAD_REQUEST, "Add an English title for the English article");
      }
      p.setSubmitter(actor);
      p.setStatus("PENDING_REVIEW");
      p.setReviewNote(null);
    } else if ("unpublish".equals(action)) {
      p.setStatus("DRAFT");
      p.setPublishedAt(null);
      p.setReviewer(null);
      p.setReviewedAt(null);
    } else {
      if (!admin(auth)) {
        throw error(HttpStatus.FORBIDDEN, "Only an admin can review articles");
      }
      if (!"PENDING_REVIEW".equals(p.getStatus())) {
        throw error(HttpStatus.CONFLICT, "This article is not awaiting review");
      }
      if (actor.getId().equals(p.getAuthor().getId())
          || actor.getId().equals(p.getLastEditor().getId())
          || actor.getId().equals(p.getSubmitter().getId())) {
        throw error(HttpStatus.FORBIDDEN, "A different admin must review this article");
      }
      if (!Set.of("approve", "request-changes").contains(action)) {
        throw error(HttpStatus.BAD_REQUEST, "Unknown review action");
      }
      if ("request-changes".equals(action) && clean(r.note()) == null) {
        throw error(HttpStatus.BAD_REQUEST, "Explain the requested changes");
      }
      p.setReviewer(actor);
      p.setReviewedAt(Instant.now());
      p.setReviewNote(clean(r.note()));
      p.setStatus("approve".equals(action) ? "PUBLISHED" : "CHANGES_REQUESTED");
      p.setPublishedAt("approve".equals(action) ? Instant.now() : null);
    }
    return response(posts.saveAndFlush(p), true, true);
  }

  private BlogPost locked(UUID id, Long revision) {
    var p =
        posts.findForUpdate(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Article not found"));
    if (revision == null || p.getRevision() != revision) {
      throw error(HttpStatus.CONFLICT, "The article changed. Reload before saving or reviewing");
    }
    return p;
  }

  private void access(BlogPost p, Authentication a) {
    if (!admin(a) && !p.getAuthor().getId().equals(current.getCurrentUserId(a))) {
      throw error(HttpStatus.FORBIDDEN, "This article belongs to another author");
    }
  }

  private boolean admin(Authentication a) {
    return a != null
        && a.getAuthorities().stream()
            .anyMatch(x -> Set.of("ROLE_ADMIN", "ROLE_SUPER_ADMIN").contains(x.getAuthority()));
  }

  private BlogPostResponse response(BlogPost p, boolean body, boolean management) {
    boolean english =
        !management
            && "en"
                .equalsIgnoreCase(
                    org.springframework.context.i18n.LocaleContextHolder.getLocale().getLanguage())
            && p.getTitleEn() != null
            && p.getBodyEn() != null;
    return new BlogPostResponse(
        p.getId(),
        english ? p.getTitleEn() : p.getTitle(),
        management ? p.getTitleEn() : null,
        p.getSlug(),
        english ? localized.text(p.getExcerpt(), p.getExcerptEn()) : p.getExcerpt(),
        management ? p.getExcerptEn() : null,
        management ? p.getCoverObjectKey() : null,
        assets.publicUrl(p.getCoverObjectKey()),
        body ? (english ? p.getBodyEn() : p.getBody()) : null,
        management && body ? p.getBodyEn() : null,
        p.getStatus(),
        p.getAuthor().getId(),
        (p.getAuthorName() == null ? p.getAuthor().getFullName() : p.getAuthorName()),
        p.getTopicTag(),
        management ? p.getLastEditor().getId() : null,
        management && p.getSubmitter() != null ? p.getSubmitter().getId() : null,
        management && p.getReviewer() != null ? p.getReviewer().getId() : null,
        management ? p.getReviewNote() : null,
        p.getPublishedAt(),
        p.getUpdatedAt(),
        p.getRevision());
  }

  private String clean(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private ResponseStatusException error(HttpStatus status, String message) {
    return new ResponseStatusException(status, message);
  }
}
