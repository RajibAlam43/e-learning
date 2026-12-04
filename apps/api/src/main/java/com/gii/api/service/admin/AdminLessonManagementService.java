package com.gii.api.service.admin;

import com.gii.api.model.request.lesson.CreateLessonRequest;
import com.gii.api.model.request.lesson.UpdateLessonRequest;
import com.gii.api.model.response.admin.AdminLessonDetailResponse;
import com.gii.api.model.response.admin.AdminLessonResourceResponse;
import com.gii.api.model.response.admin.AdminMediaAssetResponse;
import com.gii.api.model.response.admin.LessonVideoUploadStatusResponse;
import com.gii.api.service.progress.EnrollmentCompletionService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.course.CourseSection;
import com.gii.common.entity.course.Lesson;
import com.gii.common.entity.course.MediaAsset;
import com.gii.common.entity.course.SectionItem;
import com.gii.common.enums.LessonResourcePurpose;
import com.gii.common.enums.LessonResourceType;
import com.gii.common.enums.LessonType;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.ReleaseType;
import com.gii.common.enums.SectionItemType;
import com.gii.common.repository.course.CourseSectionRepository;
import com.gii.common.repository.course.LessonRepository;
import com.gii.common.repository.course.LessonResourceRepository;
import com.gii.common.repository.course.MediaAssetRepository;
import com.gii.common.repository.course.MuxVideoUploadRepository;
import com.gii.common.repository.course.SectionItemRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminLessonManagementService {

  private final CourseSectionRepository sectionRepository;
  private final LessonRepository lessonRepository;
  private final MediaAssetRepository mediaAssetRepository;
  private final MuxVideoUploadRepository videoUploads;
  private final LessonResourceRepository resourceRepository;
  private final SectionItemRepository sectionItemRepository;
  private final AssetUrlService assetUrlService;
  private final EnrollmentCompletionService enrollmentCompletionService;

  @Transactional(readOnly = true)
  public AdminLessonDetailResponse get(UUID lessonId) {
    Lesson lesson =
        lessonRepository
            .findById(lessonId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found"));
    return toDetail(lesson);
  }

  public AdminLessonDetailResponse create(UUID sectionId, CreateLessonRequest request) {
    CourseSection section =
        sectionRepository
            .findById(sectionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));

    ensurePositionAvailable(section.getId(), request.position(), null);

    Lesson lesson =
        Lesson.builder()
            .section(section)
            .title(request.title().trim())
            .titleEn(request.titleEn())
            .slug(request.slug().trim())
            .position(request.position())
            .lessonType(parseLessonType(request.lessonType()))
            .isMandatory(!Boolean.FALSE.equals(request.isMandatory()))
            .isFree(Boolean.TRUE.equals(request.isFree()))
            .durationSeconds(request.durationSeconds())
            .transcriptUrl(request.transcriptUrl())
            .releaseType(
                request.releaseType() == null
                    ? ReleaseType.IMMEDIATE
                    : ReleaseType.valueOf(request.releaseType()))
            .releaseAt(request.releaseAt())
            .unlockAfterDays(request.unlockAfterDays())
            .status(PublishStatus.DRAFT)
            .build();
    Lesson saved = lessonRepository.save(lesson);
    sectionItemRepository.save(
        SectionItem.builder()
            .section(section)
            .itemType(SectionItemType.LESSON)
            .itemId(saved.getId())
            .position(saved.getPosition())
            .build());
    return toDetail(saved);
  }

  public AdminLessonDetailResponse update(UUID lessonId, UpdateLessonRequest request) {
    Lesson lesson =
        lessonRepository
            .findById(lessonId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found"));
    if (request.title() != null) {
      lesson.setTitle(request.title().trim());
    }
    if (request.titleEn() != null) {
      lesson.setTitleEn(request.titleEn().trim());
    }
    if (request.slug() != null) {
      lesson.setSlug(request.slug().trim());
    }
    if (request.position() != null) {
      ensurePositionAvailable(lesson.getSection().getId(), request.position(), lesson.getId());
    }
    if (request.lessonType() != null) {
      LessonType requestedType = parseLessonType(request.lessonType());
      if (lesson.getStatus() == PublishStatus.PUBLISHED
          && requestedType != lesson.getLessonType()
          && (requestedType == LessonType.PDF || lesson.getLessonType() == LessonType.PDF)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Unpublish the lesson before changing its PDF lesson type");
      }
      lesson.setLessonType(requestedType);
    }
    final boolean demotedFromMandatory =
        request.isMandatory() != null
            && Boolean.TRUE.equals(lesson.getIsMandatory())
            && !request.isMandatory();
    if (request.isMandatory() != null) {
      lesson.setIsMandatory(request.isMandatory());
    }
    if (request.isFree() != null) {
      lesson.setIsFree(request.isFree());
    }
    if (request.durationSeconds() != null) {
      lesson.setDurationSeconds(request.durationSeconds());
    }
    if (request.transcriptUrl() != null) {
      lesson.setTranscriptUrl(request.transcriptUrl());
    }
    if (request.releaseType() != null) {
      lesson.setReleaseType(ReleaseType.valueOf(request.releaseType().toUpperCase()));
    }
    if (request.releaseAt() != null) {
      lesson.setReleaseAt(request.releaseAt());
    }
    if (request.unlockAfterDays() != null) {
      lesson.setUnlockAfterDays(request.unlockAfterDays());
    }
    Lesson saved = lessonRepository.save(lesson);
    SectionItem sectionItem =
        sectionItemRepository
            .findByItemTypeAndItemId(SectionItemType.LESSON, saved.getId())
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Section item missing"));
    if (request.position() != null) {
      sectionItem.setPosition(request.position());
    }
    sectionItemRepository.save(sectionItem);
    if (demotedFromMandatory) {
      lessonRepository.flush();
      enrollmentCompletionService.refreshCourse(saved.getSection().getOwnerId());
    }
    return toDetail(saved);
  }

  public void delete(UUID lessonId) {
    Lesson lesson =
        lessonRepository
            .findById(lessonId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found"));
    final UUID courseId = lesson.getSection().getOwnerId();
    sectionItemRepository.deleteByItemTypeAndItemId(SectionItemType.LESSON, lesson.getId());
    lessonRepository.delete(lesson);
    lessonRepository.flush();
    enrollmentCompletionService.refreshCourse(courseId);
  }

  public void publish(UUID lessonId) {
    Lesson lesson =
        lessonRepository
            .findById(lessonId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found"));
    if (lesson.getLessonType() == LessonType.PDF
        && !resourceRepository.existsByLessonIdAndPurposeAndResourceType(
            lessonId, LessonResourcePurpose.PRIMARY_CONTENT, LessonResourceType.PDF)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "PDF lesson requires a primary PDF resource before publishing");
    }
    lesson.setStatus(PublishStatus.PUBLISHED);
    lessonRepository.save(lesson);
  }

  public void unpublish(UUID lessonId) {
    Lesson lesson =
        lessonRepository
            .findById(lessonId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found"));
    lesson.setStatus(PublishStatus.DRAFT);
    lessonRepository.saveAndFlush(lesson);
    enrollmentCompletionService.refreshCourse(lesson.getSection().getOwnerId());
  }

  private void ensurePositionAvailable(
      UUID sectionId, Integer requestedPosition, UUID currentLessonId) {
    if (requestedPosition == null || requestedPosition <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "position must be positive");
    }
    sectionItemRepository
        .findBySectionIdAndPosition(sectionId, requestedPosition)
        .ifPresent(item -> {
          boolean sameLesson =
              item.getItemType() == SectionItemType.LESSON
                  && currentLessonId != null
                  && currentLessonId.equals(item.getItemId());
          if (!sameLesson) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Position is already used in this section");
          }
        });
  }

  AdminLessonDetailResponse toDetail(Lesson lesson) {
    MediaAsset mediaAsset = mediaAssetRepository.findByLessonId(lesson.getId()).orElse(null);
    AdminMediaAssetResponse media =
        mediaAsset == null
            ? null
            : AdminMediaAssetResponse.builder()
                .mediaAssetId(mediaAsset.getId())
                .lessonId(lesson.getId())
                .provider(mediaAsset.getProvider().name())
                .assetType(mediaAsset.getAssetType().name())
                .providerAssetId(mediaAsset.getProviderAssetId())
                .providerLibraryId(mediaAsset.getProviderLibraryId())
                .playbackId(mediaAsset.getPlaybackId())
                .playbackPolicy(
                    mediaAsset.getPlaybackPolicy() != null
                        ? mediaAsset.getPlaybackPolicy().name()
                        : null)
                .fileUrl(mediaAsset.getFileUrl())
                .title(mediaAsset.getTitle())
                .titleEn(mediaAsset.getTitleEn())
                .thumbnailObjectKey(mediaAsset.getThumbnailObjectKey())
                .thumbnailUrl(assetUrlService.publicUrl(mediaAsset.getThumbnailObjectKey()))
                .maxResolution(mediaAsset.getMaxResolution())
                .durationSec(mediaAsset.getDurationSec())
                .status(mediaAsset.getStatus().name())
                .preferredPlaybackMode(
                    mediaAsset.getPreferredPlaybackMode() != null
                        ? mediaAsset.getPreferredPlaybackMode().name()
                        : null)
                .createdBy(
                    mediaAsset.getCreatedBy() != null ? mediaAsset.getCreatedBy().getId() : null)
                .createdAt(mediaAsset.getCreatedAt())
                .updatedAt(mediaAsset.getUpdatedAt())
                .build();

    List<AdminLessonResourceResponse> allResources =
        resourceRepository.findByLessonIdOrderByPositionAsc(lesson.getId()).stream()
            .map(r ->
                AdminLessonResourceResponse.builder()
                    .resourceId(r.getId())
                    .lessonId(lesson.getId())
                    .title(r.getTitle())
                    .titleEn(r.getTitleEn())
                    .resourceType(r.getResourceType())
                    .purpose(r.getPurpose())
                    .mimeType(r.getMimeType())
                    .fileUrl(r.getFileUrl())
                    .objectKey(r.getFileObjectKey())
                    .position(r.getPosition())
                    .createdAt(r.getCreatedAt())
                    .updatedAt(r.getUpdatedAt())
                    .build())
            .toList();
    AdminLessonResourceResponse primaryResource =
        allResources.stream()
            .filter(r -> r.purpose() == LessonResourcePurpose.PRIMARY_CONTENT)
            .findFirst()
            .orElse(null);
    List<AdminLessonResourceResponse> resources =
        allResources.stream()
            .filter(r -> r.purpose() == LessonResourcePurpose.SUPPLEMENTARY)
            .toList();

    return AdminLessonDetailResponse.builder()
        .lessonId(lesson.getId())
        .title(lesson.getTitle())
        .titleEn(lesson.getTitleEn())
        .slug(lesson.getSlug())
        .position(positionOf(lesson))
        .lessonType(lesson.getLessonType().name())
        .status(lesson.getStatus().name())
        .isMandatory(lesson.getIsMandatory())
        .isFree(lesson.getIsFree())
        .durationSeconds(lesson.getDurationSeconds())
        .transcriptUrl(lesson.getTranscriptUrl())
        .releaseType(lesson.getReleaseType() != null ? lesson.getReleaseType().name() : null)
        .releaseAt(lesson.getReleaseAt())
        .unlockAfterDays(lesson.getUnlockAfterDays())
        .publishedAt(null)
        .createdAt(lesson.getCreatedAt())
        .updatedAt(lesson.getUpdatedAt())
        .mediaAsset(media)
        .videoUpload(
            videoUploads
                .findFirstByLessonIdOrderByCreatedAtDesc(lesson.getId())
                .map(upload ->
                    LessonVideoUploadStatusResponse.builder()
                        .uploadId(upload.getUploadId())
                        .filename(upload.getFilename())
                        .status(
                            upload.getStatus() == com.gii.common.enums.MuxUploadStatus.WAITING
                                    && upload.getExpiresAt().isBefore(java.time.Instant.now())
                                ? "EXPIRED"
                                : upload.getStatus().name())
                        .expiresAt(upload.getExpiresAt())
                        .build())
                .orElse(null))
        .primaryResource(primaryResource)
        .resources(resources)
        .build();
  }

  private LessonType parseLessonType(String lessonType) {
    try {
      LessonType parsed = LessonType.valueOf(lessonType.trim().toUpperCase());
      if (parsed == LessonType.QUIZ) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Quizzes are standalone section items and cannot be created as lessons");
      }
      return parsed;
    } catch (ResponseStatusException e) {
      throw e;
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid lessonType");
    }
  }

  private Integer positionOf(Lesson lesson) {
    return sectionItemRepository
        .findByItemTypeAndItemId(SectionItemType.LESSON, lesson.getId())
        .map(SectionItem::getPosition)
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Section item missing"));
  }
}
