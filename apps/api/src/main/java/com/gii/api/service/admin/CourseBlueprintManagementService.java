package com.gii.api.service.admin;

import com.gii.api.model.request.admin.CreateBlueprintRequest;
import com.gii.api.model.request.admin.UpdateCourseRequest;
import com.gii.api.model.response.admin.AdminCourseDetailResponse;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.course.BlueprintCategory;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.course.CourseCategory;
import com.gii.common.entity.course.CourseTemplate;
import com.gii.common.enums.CourseLanguage;
import com.gii.common.enums.CourseLevel;
import com.gii.common.enums.MediaProvider;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.course.BlueprintCategoryRepository;
import com.gii.common.repository.course.CategoryRepository;
import com.gii.common.repository.course.CourseCategoryRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.course.CourseSectionRepository;
import com.gii.common.repository.course.CourseTemplateRepository;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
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
@Transactional
public class CourseBlueprintManagementService {
  private final CourseTemplateRepository templates;
  private final CourseRepository offerings;
  private final CategoryRepository categories;
  private final BlueprintCategoryRepository blueprintCategories;
  private final CourseCategoryRepository courseCategories;
  private final CourseSectionRepository sections;
  private final AdminCourseManagementService management;
  private final CurrentUserService currentUser;
  private final AssetUrlService assets;
  private final com.gii.api.service.academic.CoursePrerequisiteManagementService prerequisites;

  @Transactional(readOnly = true)
  public List<AdminCourseDetailResponse> list() {
    return templates
        .findAll(org.springframework.data.domain.Sort.by("createdAt").descending())
        .stream()
        .flatMap(t -> {
          if (t.getStudyMode() == StudyMode.SELF_PACED) {
            var courses = offerings.findByTemplateId(t.getId());
            if (!courses.isEmpty()) {
              return courses.stream().map(course -> management.get(course.getId()));
            }
          }
          return java.util.stream.Stream.of(management.describeBlueprint(t.getId()));
        })
        .toList();
  }

  public AdminCourseDetailResponse create(CreateBlueprintRequest r, Authentication authentication) {
    if (templates.existsBySlug(r.slug().trim())) {
      bad("A course blueprint with this slug already exists");
    }
    validateCreation(r);
    validateCredits(r.credits());
    var t =
        CourseTemplate.builder()
            .title(r.title().trim())
            .slug(r.slug().trim())
            .studyMode(r.studyMode())
            .managedWorkflow(true)
            .credits(r.credits())
            .build();
    if (r.titleEn() != null) {
      t.setTitleEn(r.titleEn());
    }
    if (r.shortDescription() != null) {
      t.setShortDescription(r.shortDescription());
    }
    if (r.shortDescriptionEn() != null) {
      t.setShortDescriptionEn(r.shortDescriptionEn());
    }
    if (r.description() != null) {
      t.setDescription(r.description());
    }
    if (r.descriptionEn() != null) {
      t.setDescriptionEn(r.descriptionEn());
    }
    if (r.highlights() != null) {
      t.setHighlights(r.highlights());
    }
    if (r.highlightsEn() != null) {
      t.setHighlightsEn(r.highlightsEn());
    }
    if (r.courseOutcomes() != null) {
      t.setCourseOutcomes(r.courseOutcomes());
    }
    if (r.courseOutcomesEn() != null) {
      t.setCourseOutcomesEn(r.courseOutcomesEn());
    }
    if (r.requirements() != null) {
      t.setRequirements(r.requirements());
    }
    if (r.requirementsEn() != null) {
      t.setRequirementsEn(r.requirementsEn());
    }
    if (r.level() != null) {
      t.setLevel(r.level());
    }
    if (r.language() != null) {
      t.setLanguage(r.language());
    }
    if (r.estimatedDurationMinutes() != null) {
      t.setEstimatedDurationMinutes(r.estimatedDurationMinutes());
    }
    if (r.targetAudience() != null) {
      t.setTargetAudience(r.targetAudience());
    }
    if (r.targetAudienceEn() != null) {
      t.setTargetAudienceEn(r.targetAudienceEn());
    }
    if (r.lessonCount() != null) {
      t.setLessonCount(r.lessonCount());
    }
    if (r.videoCount() != null) {
      t.setVideoCount(r.videoCount());
    }
    if (r.liveSessionCount() != null) {
      t.setLiveSessionCount(r.liveSessionCount());
    }
    if (r.quizCount() != null) {
      t.setQuizCount(r.quizCount());
    }
    if (r.recordedHoursCount() != null) {
      t.setRecordedHoursCount(r.recordedHoursCount());
    }
    t.setThumbnailObjectKey(assets.normalizeThumbnailKey(r.thumbnailObjectKey(), "courses"));
    t.setYoutubeVideoId(r.video() == null ? null : r.video().sourceId());
    t.setPrerequisites(lines(r.prerequisites()));
    t.setPrerequisitesEn(lines(r.prerequisitesEn()));
    templates.saveAndFlush(t);
    replaceCategories(t, r.categoryIds());
    if (r.prerequisiteCourseIds() != null) {
      prerequisites.save(t.getId(), r.prerequisiteCourseIds());
    }
    if (r.studyMode() == StudyMode.COHORT_BASED) {
      return management.describeBlueprint(t.getId());
    }
    var offering =
        Course.builder()
            .template(t)
            .slug(r.slug().trim())
            .studyMode(StudyMode.SELF_PACED)
            .priceBdt(r.priceBdt() == null ? BigDecimal.ZERO : r.priceBdt())
            .isFree(Boolean.TRUE.equals(r.isFree()))
            .accessDurationDays(r.accessDurationDays())
            .createdBy(currentUser.getCurrentUser(authentication))
            .build();
    offerings.saveAndFlush(offering);
    courseCategories.saveAll(
        blueprintCategories.findByTemplateId(t.getId()).stream()
            .map(c -> CourseCategory.builder().course(offering).category(c.getCategory()).build())
            .toList());
    return management.get(offering.getId());
  }

  public AdminCourseDetailResponse update(UUID id, UpdateCourseRequest r) {
    var t =
        templates
            .findByIdForUpdate(id)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Blueprint not found"));
    if (r.getPriceBdt() != null
        || r.getIsFree() != null
        || r.isSemesterIdPresent()
        || r.isTimezonePresent()
        || r.isStartsAtPresent()
        || r.isEndsAtPresent()
        || r.isEnrollmentStartsAtPresent()
        || r.isEnrollmentEndsAtPresent()
        || r.isCapacityPresent()
        || r.isAccessDurationDaysPresent()) {
      bad(
          "Pricing, semester, scheduling and enrollment settings "
              + "belong to an offering, not a blueprint");
    }
    if (r.getStudyMode() != null && !t.getStudyMode().name().equals(r.getStudyMode())) {
      bad("Study mode cannot be changed after course creation");
    }
    if (r.getCredits() != null) {
      validateCredits(r.getCredits());
      t.setCredits(r.getCredits());
    }
    if (r.getTitle() != null) {
      if (r.getTitle().isBlank()) {
        bad("Course title is required");
      }
      t.setTitle(r.getTitle().trim());
    }
    if (r.getSlug() != null && !r.getSlug().equals(t.getSlug())) {
      if (r.getSlug().isBlank() || templates.existsBySlug(r.getSlug().trim())) {
        bad("Choose a non-empty, unique blueprint slug");
      }
      t.setSlug(r.getSlug().trim());
    }
    if (r.getTitleEn() != null) {
      t.setTitleEn(r.getTitleEn());
    }
    if (r.getShortDescription() != null) {
      t.setShortDescription(r.getShortDescription());
    }
    if (r.getShortDescriptionEn() != null) {
      t.setShortDescriptionEn(r.getShortDescriptionEn());
    }
    if (r.getDescription() != null) {
      t.setDescription(r.getDescription());
    }
    if (r.getDescriptionEn() != null) {
      t.setDescriptionEn(r.getDescriptionEn());
    }
    if (r.getHighlights() != null) {
      t.setHighlights(r.getHighlights());
    }
    if (r.getHighlightsEn() != null) {
      t.setHighlightsEn(r.getHighlightsEn());
    }
    if (r.getCourseOutcomes() != null) {
      t.setCourseOutcomes(r.getCourseOutcomes());
    }
    if (r.getCourseOutcomesEn() != null) {
      t.setCourseOutcomesEn(r.getCourseOutcomesEn());
    }
    if (r.getRequirements() != null) {
      t.setRequirements(r.getRequirements());
    }
    if (r.getRequirementsEn() != null) {
      t.setRequirementsEn(r.getRequirementsEn());
    }
    if (r.getEstimatedDurationMinutes() != null) {
      t.setEstimatedDurationMinutes(r.getEstimatedDurationMinutes());
    }
    if (r.getTargetAudience() != null) {
      t.setTargetAudience(r.getTargetAudience());
    }
    if (r.getTargetAudienceEn() != null) {
      t.setTargetAudienceEn(r.getTargetAudienceEn());
    }
    if (r.getLessonCount() != null) {
      t.setLessonCount(r.getLessonCount());
    }
    if (r.getVideoCount() != null) {
      t.setVideoCount(r.getVideoCount());
    }
    if (r.getLiveSessionCount() != null) {
      t.setLiveSessionCount(r.getLiveSessionCount());
    }
    if (r.getQuizCount() != null) {
      t.setQuizCount(r.getQuizCount());
    }
    if (r.getRecordedHoursCount() != null) {
      t.setRecordedHoursCount(r.getRecordedHoursCount());
    }
    if (r.getThumbnailObjectKey() != null) {
      t.setThumbnailObjectKey(assets.normalizeThumbnailKey(r.getThumbnailObjectKey(), "courses"));
    }
    if (r.isVideoPresent()) {
      t.setYoutubeVideoId(r.getVideo() == null ? null : r.getVideo().sourceId());
    }
    if (r.getLevel() != null) {
      t.setLevel(CourseLevel.valueOf(r.getLevel()));
    }
    if (r.getLanguage() != null) {
      t.setLanguage(CourseLanguage.valueOf(r.getLanguage()));
    }
    if (r.getPrerequisites() != null) {
      t.setPrerequisites(lines(r.getPrerequisites()));
    }
    if (r.getPrerequisitesEn() != null) {
      t.setPrerequisitesEn(lines(r.getPrerequisitesEn()));
    }
    if (r.getCategoryIds() != null) {
      replaceCategories(t, r.getCategoryIds());
    }
    templates.saveAndFlush(t);
    return management.describeBlueprint(id);
  }

  public void publish(UUID id, boolean published) {
    var t =
        templates
            .findByIdForUpdate(id)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Blueprint not found"));
    if (published && (t.getDescription() == null || t.getDescription().isBlank())) {
      bad("Add a course description before publishing the blueprint");
    }
    if (published && blueprintCategories.findByTemplateId(id).isEmpty()) {
      bad("Select a category before publishing the blueprint");
    }
    t.setStatus(published ? PublishStatus.PUBLISHED : PublishStatus.DRAFT);
    templates.save(t);
  }

  private void replaceCategories(CourseTemplate t, List<UUID> ids) {
    var found = categories.findAllById(ids);
    if (found.size() != new HashSet<>(ids).size()) {
      bad("One or more selected categories no longer exist");
    }
    blueprintCategories.deleteByTemplateId(t.getId());
    blueprintCategories.flush();
    blueprintCategories.saveAll(
        found.stream()
            .map(c -> BlueprintCategory.builder().template(t).category(c).build())
            .toList());
  }

  private void validateCreation(CreateBlueprintRequest r) {
    if (r.timezone() != null
        || r.semesterId() != null
        || r.startsAt() != null
        || r.endsAt() != null
        || r.enrollmentStartsAt() != null
        || r.enrollmentEndsAt() != null
        || r.capacity() != null) {
      bad(
          "Semester, dates, timezone and cohort capacity are not "
              + "course creation fields. Configure them when creating a cohort offering");
    }
    if (r.studyMode() == StudyMode.COHORT_BASED
        && (r.priceBdt() != null || r.isFree() != null || r.accessDurationDays() != null)) {
      bad("Pricing and access duration belong to the cohort offering, not its blueprint");
    }
    if (Boolean.TRUE.equals(r.isFree()) && r.priceBdt() != null && r.priceBdt().signum() != 0) {
      bad("A free self-paced course must have a zero price");
    }
    if (r.video() != null && r.video().provider() != MediaProvider.YOUTUBE) {
      bad("Course introductions must use YouTube");
    }
  }

  private List<String> lines(String text) {
    return text == null
        ? null
        : Arrays.stream(text.split("[,\n]")).map(String::trim).filter(v -> !v.isEmpty()).toList();
  }

  private void validateCredits(BigDecimal credits) {
    if (credits == null
        || credits.signum() <= 0
        || credits.remainder(new BigDecimal("0.5")).signum() != 0) {
      bad("Credits must be a positive number in half-credit increments");
    }
  }

  private void bad(String message) {
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }
}
