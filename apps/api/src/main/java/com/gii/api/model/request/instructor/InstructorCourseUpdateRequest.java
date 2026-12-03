package com.gii.api.model.request.instructor;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.gii.api.model.request.admin.CourseVideoRequest;
import com.gii.api.model.request.admin.UpdateCourseRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Teaching details only. Financial, enrollment and academic settings stay admin-only. */
public record InstructorCourseUpdateRequest(
    String title,
    String titleEn,
    String slug,
    String thumbnailObjectKey,
    @Valid CourseVideoRequest video,
    String shortDescription,
    String shortDescriptionEn,
    String description,
    String descriptionEn,
    List<String> highlights,
    List<String> highlightsEn,
    List<String> courseOutcomes,
    List<String> courseOutcomesEn,
    List<String> requirements,
    List<String> requirementsEn,
    String level,
    String language,
    @PositiveOrZero Integer estimatedDurationMinutes,
    String targetAudience,
    String targetAudienceEn,
    String prerequisites,
    String prerequisitesEn,
    List<UUID> categoryIds,
    @PositiveOrZero Integer lessonCount,
    @PositiveOrZero Integer videoCount,
    @PositiveOrZero Integer quizCount,
    @PositiveOrZero Integer liveSessionCount,
    @PositiveOrZero Integer recordedHoursCount) {
  @JsonAnySetter
  public void rejectUnknown(String property, Object value) {
    throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST, "Teachers cannot change: " + property);
  }

  public UpdateCourseRequest toAdminRequest() {
    UpdateCourseRequest request = new UpdateCourseRequest();
    request.setTitle(title);
    request.setTitleEn(titleEn);
    request.setSlug(slug);
    request.setThumbnailObjectKey(thumbnailObjectKey);
    if (video != null) {
      request.setVideoValue(video);
    }
    request.setShortDescription(shortDescription);
    request.setShortDescriptionEn(shortDescriptionEn);
    request.setDescription(description);
    request.setDescriptionEn(descriptionEn);
    request.setHighlights(highlights);
    request.setHighlightsEn(highlightsEn);
    request.setCourseOutcomes(courseOutcomes);
    request.setCourseOutcomesEn(courseOutcomesEn);
    request.setRequirements(requirements);
    request.setRequirementsEn(requirementsEn);
    request.setLevel(level);
    request.setLanguage(language);
    request.setEstimatedDurationMinutes(estimatedDurationMinutes);
    request.setTargetAudience(targetAudience);
    request.setTargetAudienceEn(targetAudienceEn);
    request.setPrerequisites(prerequisites);
    request.setPrerequisitesEn(prerequisitesEn);
    request.setCategoryIds(categoryIds);
    request.setLessonCount(lessonCount);
    request.setVideoCount(videoCount);
    request.setQuizCount(quizCount);
    request.setLiveSessionCount(liveSessionCount);
    request.setRecordedHoursCount(recordedHoursCount);
    return request;
  }
}
