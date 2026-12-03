package com.gii.api.service.pub;

import com.gii.api.model.response.CourseProgramRef;
import com.gii.api.model.response.CourseSummaryResponse;
import com.gii.api.model.response.PageResponse;
import com.gii.api.model.response.academic.SemesterResponse;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.course.CourseCategory;
import com.gii.common.entity.course.CourseInstructor;
import com.gii.common.enums.CourseLanguage;
import com.gii.common.enums.CourseLevel;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.ReviewStatus;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.course.CourseCategoryRepository;
import com.gii.common.repository.course.CourseInstructorRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.course.CourseReviewRepository;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AllCoursesService {

  private static final int MAX_PAGE_SIZE = 20;
  private static final String DEFAULT_SORT_FIELD = "publishedAt";
  private static final List<String> ALLOWED_SORT_FIELDS =
      List.of("publishedAt", "priceBdt", "title");

  private final CourseRepository courseRepository;
  private final CourseCategoryRepository courseCategoryRepository;
  private final CourseInstructorRepository courseInstructorRepository;
  private final CourseReviewRepository courseReviewRepository;
  private final CollectionCourseRepository collectionCourseRepository;
  private final AssetUrlService assetUrlService;
  private final LocalizedContentService localizedContentService;

  public PageResponse<CourseSummaryResponse> execute(
      List<String> categorySlugs, CourseLevel level, CourseLanguage language, Pageable pageable) {
    Pageable safePageable = createSafePageable(pageable);

    Specification<Course> spec =
        Specification.where(CourseSpecifications.hasStatus(PublishStatus.PUBLISHED))
            .and(CourseSpecifications.hasAnyCategorySlug(categorySlugs))
            .and(CourseSpecifications.hasLevel(level))
            .and(CourseSpecifications.hasLanguage(language));

    Page<Course> coursePage = courseRepository.findAll(spec, safePageable);
    List<Course> courseList = coursePage.getContent();
    List<UUID> courseIds = courseList.stream().map(Course::getId).toList();

    Map<UUID, List<String>> categoryNamesByCourseId = getCategoryNamesByCourseId(courseIds);
    Map<UUID, List<String>> instructorNamesByCourseId = getInstructorNamesByCourseId(courseIds);
    Map<UUID, ReviewAggregate> reviewsByCourseId = getReviewAggregates(courseIds);
    Map<UUID, List<CourseProgramRef>> programsByCourseId = getProgramsByCourseId(courseIds);

    List<CourseSummaryResponse> courses =
        courseList.stream()
            .map(course ->
                toCourseSummaryResponse(
                    course,
                    categoryNamesByCourseId.getOrDefault(course.getId(), List.of()),
                    instructorNamesByCourseId.getOrDefault(course.getId(), List.of()),
                    reviewsByCourseId.getOrDefault(course.getId(), ReviewAggregate.EMPTY),
                    programsByCourseId.getOrDefault(course.getId(), List.of())))
            .toList();

    return PageResponse.<CourseSummaryResponse>builder()
        .content(courses)
        .page(coursePage.getNumber())
        .size(coursePage.getSize())
        .totalElements(coursePage.getTotalElements())
        .totalPages(coursePage.getTotalPages())
        .build();
  }

  public List<CourseSummaryResponse> executeFeatured(int requestedLimit) {
    int limit = Math.clamp(requestedLimit, 1, MAX_PAGE_SIZE);
    Pageable pageable =
        PageRequest.of(
            0,
            limit,
            Sort.by(
                Sort.Order.asc("featuredPosition"),
                Sort.Order.desc("featuredAt"),
                Sort.Order.desc("id")));
    List<Course> courses =
        courseRepository
            .findByStatusAndIsFeaturedTrue(PublishStatus.PUBLISHED, pageable)
            .getContent();
    List<UUID> courseIds = courses.stream().map(Course::getId).toList();
    Map<UUID, List<String>> categories = getCategoryNamesByCourseId(courseIds);
    Map<UUID, List<String>> instructors = getInstructorNamesByCourseId(courseIds);
    Map<UUID, ReviewAggregate> reviews = getReviewAggregates(courseIds);
    Map<UUID, List<CourseProgramRef>> programs = getProgramsByCourseId(courseIds);
    return courses.stream()
        .map(course ->
            toCourseSummaryResponse(
                course,
                categories.getOrDefault(course.getId(), List.of()),
                instructors.getOrDefault(course.getId(), List.of()),
                reviews.getOrDefault(course.getId(), ReviewAggregate.EMPTY),
                programs.getOrDefault(course.getId(), List.of())))
        .toList();
  }

  private Pageable createSafePageable(Pageable pageable) {
    int pageNumber = Math.max(pageable.getPageNumber(), 0);
    int pageSize = Math.clamp(pageable.getPageSize(), 1, MAX_PAGE_SIZE);
    Sort safeSort = sanitizeSort(pageable.getSort());
    return PageRequest.of(pageNumber, pageSize, safeSort);
  }

  private Sort sanitizeSort(Sort requestedSort) {
    Sort defaultSort = Sort.by(Sort.Order.desc(DEFAULT_SORT_FIELD), Sort.Order.desc("id"));

    if (requestedSort == null || requestedSort.isUnsorted()) {
      return defaultSort;
    }

    List<Sort.Order> safeOrders =
        requestedSort.stream()
            .filter(order -> ALLOWED_SORT_FIELDS.contains(order.getProperty()))
            .map(order ->
                order.getProperty().equals("title")
                    ? new Sort.Order(order.getDirection(), "title")
                    : order)
            .toList();

    if (safeOrders.isEmpty()) {
      return defaultSort;
    }

    if (safeOrders.stream().noneMatch(order -> order.getProperty().equals("id"))) {
      safeOrders = new java.util.ArrayList<>(safeOrders);
      safeOrders.add(Sort.Order.desc("id"));
    }

    return Sort.by(safeOrders);
  }

  private Map<UUID, List<String>> getCategoryNamesByCourseId(List<UUID> courseIds) {
    if (courseIds.isEmpty()) {
      return Map.of();
    }

    List<CourseCategory> courseCategories = courseCategoryRepository.findByCourseIds(courseIds);
    Map<UUID, List<UUID>> courseIdsByTemplateId =
        courseRepository.findAllById(courseIds).stream()
            .collect(
                Collectors.groupingBy(
                    course -> course.getId(),
                    Collectors.mapping(Course::getId, Collectors.toList())));
    Map<UUID, List<String>> result = new HashMap<>();
    for (CourseCategory courseCategory : courseCategories) {
      for (UUID courseId :
          courseIdsByTemplateId.getOrDefault(courseCategory.getCourse().getId(), List.of())) {
        result
            .computeIfAbsent(courseId, ignored -> new java.util.ArrayList<>())
            .add(
                localizedContentService.text(
                    courseCategory.getCategory().getName(),
                    courseCategory.getCategory().getNameEn()));
      }
    }
    result.replaceAll((key, value) -> new java.util.ArrayList<>(new LinkedHashSet<>(value)));
    return result;
  }

  private Map<UUID, List<String>> getInstructorNamesByCourseId(List<UUID> courseIds) {
    if (courseIds.isEmpty()) {
      return Map.of();
    }

    List<CourseInstructor> instructors = courseInstructorRepository.findByCourseIds(courseIds);
    return instructors.stream()
        .collect(
            Collectors.groupingBy(
                instructor -> instructor.getCourse().getId(),
                Collectors.collectingAndThen(
                    Collectors.mapping(
                        instructor -> instructor.getInstructor().getFullName(),
                        Collectors.toList()),
                    names -> new java.util.ArrayList<>(new LinkedHashSet<>(names)))));
  }

  private CourseSummaryResponse toCourseSummaryResponse(
      Course course,
      List<String> categoryNames,
      List<String> instructorNames,
      ReviewAggregate reviews,
      List<CourseProgramRef> programs) {
    return CourseSummaryResponse.builder()
        .programs(programs)
        .id(course.getId())
        .title(localizedContentService.text(course.getTitle(), course.getTitleEn()))
        .slug(course.getSlug())
        .shortDescription(
            localizedContentService.text(
                course.getShortDescription(), course.getShortDescriptionEn()))
        .thumbnailUrl(assetUrlService.publicUrl(course.getThumbnailObjectKey()))
        .priceBdt(course.getPriceBdt())
        .studyMode(course.getStudyMode())
        .credits(course.getCredits())
        .semester(course.getSemester() == null ? null : SemesterResponse.from(course.getSemester()))
        .startsAt(course.getStartsAt())
        .endsAt(course.getEndsAt())
        .level(course.getLevel())
        .language(course.getLanguage())
        .publishedAt(course.getPublishedAt())
        .categoryNames(categoryNames.stream().sorted(Comparator.naturalOrder()).toList())
        .instructorNames(instructorNames.stream().sorted(Comparator.naturalOrder()).toList())
        .lessonCount(course.getLessonCount())
        .videoCount(course.getVideoCount())
        .quizCount(course.getQuizCount())
        .liveSessionCount(course.getLiveSessionCount())
        .recordedHoursCount(course.getRecordedHoursCount())
        .averageRating(reviews.averageRating())
        .totalReviews(reviews.totalReviews())
        .build();
  }

  private Map<UUID, List<CourseProgramRef>> getProgramsByCourseId(List<UUID> courseIds) {
    if (courseIds.isEmpty()) {
      return Map.of();
    }
    var courses = courseRepository.findAllById(courseIds);
    var grouped =
        collectionCourseRepository
            .findPublishedByTemplateIds(
                courses.stream().map(c -> c.getTemplate().getId()).distinct().toList(),
                PublishStatus.PUBLISHED)
            .stream()
            .collect(
                Collectors.groupingBy(
                    cc -> cc.getCourse().getTemplate().getId(),
                    Collectors.mapping(this::toProgramRef, Collectors.toList())));
    Map<UUID, List<CourseProgramRef>> result = new HashMap<>();
    courses.forEach(c ->
        result.put(
            c.getId(),
            grouped.getOrDefault(c.getTemplate().getId(), List.of()).stream().distinct().toList()));
    return result;
  }

  private CourseProgramRef toProgramRef(CollectionCourse collectionCourse) {
    var collection = collectionCourse.getCollection();
    return CourseProgramRef.builder()
        .id(collection.getId())
        .title(localizedContentService.text(collection.getTitle(), collection.getTitleEn()))
        .slug(collection.getSlug())
        .build();
  }

  private Map<UUID, ReviewAggregate> getReviewAggregates(List<UUID> courseIds) {
    if (courseIds.isEmpty()) {
      return Map.of();
    }
    Map<UUID, ReviewAggregate> result = new HashMap<>();
    for (Object[] row :
        courseReviewRepository.aggregateByCourseIdsAndStatus(courseIds, ReviewStatus.PUBLISHED)) {
      result.put(
          (UUID) row[0],
          new ReviewAggregate(
              row[1] == null ? null : ((Number) row[1]).doubleValue(),
              ((Number) row[2]).longValue()));
    }
    return result;
  }

  private record ReviewAggregate(Double averageRating, Long totalReviews) {
    private static final ReviewAggregate EMPTY = new ReviewAggregate(null, 0L);
  }
}
