package com.gii.api.service.lesson;

import com.gii.api.model.response.lesson.LessonContentResponse;
import com.gii.api.model.response.lesson.LessonProgressResponse;
import com.gii.api.model.response.lesson.LessonResourceResponse;
import com.gii.api.model.response.lesson.MediaPlaybackResponse;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.api.service.storage.R2PresignedUrlService;
import com.gii.api.service.storage.R2PresignedUrlService.Disposition;
import com.gii.common.entity.course.Lesson;
import com.gii.common.entity.course.MediaAsset;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.entity.enrollment.LessonProgress;
import com.gii.common.enums.LessonResourcePurpose;
import com.gii.common.enums.MediaStatus;
import com.gii.common.enums.SectionItemType;
import com.gii.common.repository.course.LessonResourceRepository;
import com.gii.common.repository.course.MediaAssetRepository;
import com.gii.common.repository.course.SectionItemRepository;
import com.gii.common.repository.enrollment.LessonProgressRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LessonContentService {

  private final LessonAccessService lessonAccessService;
  private final LessonProgressRepository lessonProgressRepository;
  private final MediaAssetRepository mediaAssetRepository;
  private final LessonResourceRepository lessonResourceRepository;
  private final AssetUrlService assetUrlService;
  private final LocalizedContentService localizedContentService;
  private final SectionItemRepository sectionItemRepository;
  private final R2PresignedUrlService r2PresignedUrlService;

  public LessonContentResponse execute(UUID lessonId, Authentication authentication) {
    UUID userId = lessonAccessService.requireCurrentUserId(authentication);
    Lesson lesson = lessonAccessService.requirePublishedLesson(lessonId);
    Enrollment enrollment = lessonAccessService.requireActiveEnrollment(userId, lesson);
    return buildResponse(lesson, enrollment);
  }

  public LessonContentResponse execute(
      UUID courseId, UUID lessonId, Authentication authentication) {
    UUID userId = lessonAccessService.requireCurrentUserId(authentication);
    Lesson lesson = lessonAccessService.requirePublishedLesson(lessonId);
    Enrollment enrollment = lessonAccessService.requireActiveEnrollment(userId, courseId, lesson);
    return buildResponse(lesson, enrollment);
  }

  public LessonContentResponse preview(Lesson lesson, Enrollment enrollment) {
    return buildResponse(lesson, enrollment);
  }

  private LessonContentResponse buildResponse(Lesson lesson, Enrollment enrollment) {
    Instant now = Instant.now();
    boolean accessible =
        lesson.getSection().getCourse() == null
            || lessonAccessService.isLessonAccessible(lesson, enrollment, now);
    if (!accessible) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Lesson is not available yet");
    }

    LessonProgress progress =
        enrollment.getId() == null
            ? null
            : lessonProgressRepository
                .findById(
                    com.gii.common.entity.enrollment.LessonProgressId.builder()
                        .enrollmentId(enrollment.getId())
                        .lessonId(lesson.getId())
                        .build())
                .orElse(null);

    String courseThumbnailUrl =
        assetUrlService.publicUrl(enrollment.getCourse().getThumbnailObjectKey());
    MediaPlaybackResponse media =
        toLessonPlayback(
            mediaAssetRepository.findByLessonId(lesson.getId()).orElse(null), courseThumbnailUrl);
    List<LessonResourceResponse> allResources =
        lessonResourceRepository.findByLessonIdOrderByPositionAsc(lesson.getId()).stream()
            .map(this::toResourceResponse)
            .toList();
    LessonResourceResponse primaryResource =
        allResources.stream()
            .filter(resource -> resource.purpose() == LessonResourcePurpose.PRIMARY_CONTENT)
            .findFirst()
            .orElse(null);
    List<LessonResourceResponse> resources =
        allResources.stream()
            .filter(resource -> resource.purpose() == LessonResourcePurpose.SUPPLEMENTARY)
            .toList();

    return LessonContentResponse.builder()
        .lessonId(lesson.getId())
        .title(localizedContentService.text(lesson.getTitle(), lesson.getTitleEn()))
        .slug(lesson.getSlug())
        .position(
            sectionItemRepository
                .findByItemTypeAndItemId(SectionItemType.LESSON, lesson.getId())
                .map(com.gii.common.entity.course.SectionItem::getPosition)
                .orElse(null))
        .lessonType(lesson.getLessonType())
        .description(null)
        .durationSeconds(lesson.getDurationSeconds())
        .transcriptUrl(lesson.getTranscriptUrl())
        .isFree(lesson.getIsFree())
        .isMandatory(lesson.getIsMandatory())
        .isAccessible(true)
        .accessReason("ENROLLED")
        .releaseAt(lesson.getReleaseAt())
        .unlockAfterDays(lesson.getUnlockAfterDays())
        .userProgress(toProgress(progress))
        .mediaPlayback(media)
        .primaryResource(primaryResource)
        .resources(resources)
        .courseId(enrollment.getCourse().getId())
        .sectionId(lesson.getSection().getId())
        .courseName(
            localizedContentService.text(
                enrollment.getCourse().getTitle(), enrollment.getCourse().getTitleEn()))
        .build();
  }

  private LessonResourceResponse toResourceResponse(
      com.gii.common.entity.course.LessonResource resource) {
    String title = localizedContentService.text(resource.getTitle(), resource.getTitleEn());
    String viewUrl =
        r2PresignedUrlService
            .generateDownloadUrl(
                resource.getFileObjectKey(), title, resource.getMimeType(), Disposition.INLINE)
            .downloadUrl();
    return LessonResourceResponse.builder()
        .resourceId(resource.getId())
        .title(title)
        .resourceType(resource.getResourceType())
        .purpose(resource.getPurpose())
        .mimeType(resource.getMimeType())
        .position(resource.getPosition())
        .downloadUrl(
            r2PresignedUrlService
                .generateDownloadUrl(
                    resource.getFileObjectKey(),
                    title,
                    resource.getMimeType(),
                    Disposition.ATTACHMENT)
                .downloadUrl())
        .viewUrl(viewUrl)
        .build();
  }

  private LessonProgressResponse toProgress(LessonProgress progress) {
    if (progress == null) {
      return LessonProgressResponse.builder()
          .completed(false)
          .completedAt(null)
          .lastPositionSec(0)
          .lastUpdatedAt(null)
          .build();
    }
    return LessonProgressResponse.builder()
        .completed(progress.getCompletedAt() != null)
        .completedAt(progress.getCompletedAt())
        .lastPositionSec(progress.getLastPositionSec())
        .lastUpdatedAt(progress.getUpdatedAt())
        .build();
  }

  private MediaPlaybackResponse toLessonPlayback(MediaAsset mediaAsset, String courseThumbnailUrl) {
    if (mediaAsset == null || mediaAsset.getStatus() != MediaStatus.READY) {
      return null;
    }

    return MediaPlaybackResponse.builder()
        .mediaAssetId(mediaAsset.getId())
        .assetType(mediaAsset.getAssetType())
        .provider(mediaAsset.getProvider())
        .title(localizedContentService.text(mediaAsset.getTitle(), mediaAsset.getTitleEn()))
        .durationSec(mediaAsset.getDurationSec())
        .maxResolution(mediaAsset.getMaxResolution())
        .youtubeVideoId(
            mediaAsset.getProvider() == com.gii.common.enums.MediaProvider.YOUTUBE
                ? mediaAsset.getProviderAssetId()
                : null)
        .muxPlaybackId(
            mediaAsset.getProvider() == com.gii.common.enums.MediaProvider.MUX
                ? mediaAsset.getPlaybackId()
                : null)
        .bunnyAssetId(
            mediaAsset.getProvider() == com.gii.common.enums.MediaProvider.BUNNY
                ? mediaAsset.getProviderAssetId()
                : null)
        .fileUrl(mediaAsset.getFileUrl())
        .preferredPlaybackMode(mediaAsset.getPreferredPlaybackMode())
        .requiresSignedUrl(mediaAsset.getProvider() != com.gii.common.enums.MediaProvider.YOUTUBE)
        .subtitlesUrl(null)
        .thumbnailUrl(
            assetUrlService.publicUrl(mediaAsset.getThumbnailObjectKey()) != null
                ? assetUrlService.publicUrl(mediaAsset.getThumbnailObjectKey())
                : courseThumbnailUrl)
        .build();
  }
}
