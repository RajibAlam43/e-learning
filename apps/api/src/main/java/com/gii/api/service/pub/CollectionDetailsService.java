package com.gii.api.service.pub;

import com.gii.api.model.response.CollectionCourseSummaryResponse;
import com.gii.api.model.response.CollectionDetailsResponse;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.academic.CoursePrerequisite;
import com.gii.common.entity.collection.Collection;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.course.CourseInstructor;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.academic.CoursePrerequisiteRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.course.CourseInstructorRepository;
import com.gii.common.repository.course.CourseTemplateRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollectionDetailsService {

  private final CollectionRepository collectionRepository;
  private final CollectionCourseRepository collectionCourseRepository;
  private final CourseInstructorRepository courseInstructorRepository;
  private final CoursePrerequisiteRepository coursePrerequisiteRepository;
  private final CourseTemplateRepository courseTemplateRepository;
  private final AssetUrlService assetUrlService;
  private final LocalizedContentService localizedContentService;
  private final com.gii.common.service.payment.ProgramSnapshotService programSnapshots;

  private Map<UUID, List<String>> getPrerequisiteTitlesByTemplateId(List<UUID> templateIds) {
    if (templateIds.isEmpty()) {
      return Map.of();
    }
    List<CoursePrerequisite> links =
        coursePrerequisiteRepository.findByCourseTemplateIdIn(templateIds);
    if (links.isEmpty()) {
      return Map.of();
    }
    List<UUID> prerequisiteTemplateIds =
        links.stream().map(CoursePrerequisite::getPrerequisiteTemplateId).distinct().toList();
    Map<UUID, String> titleByTemplateId =
        courseTemplateRepository.findAllById(prerequisiteTemplateIds).stream()
            .collect(
                Collectors.toMap(
                    template -> template.getId(),
                    template -> localizedContentService.text(
                        template.getTitle(), template.getTitleEn())));
    return links.stream()
        .collect(
            Collectors.groupingBy(
                CoursePrerequisite::getCourseTemplateId,
                Collectors.mapping(
                    link -> titleByTemplateId.get(link.getPrerequisiteTemplateId()),
                    Collectors.toList())));
  }

  public CollectionDetailsResponse execute(String slug) {
    Collection collection =
        collectionRepository
            .findBySlugAndStatus(slug, PublishStatus.PUBLISHED)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection not found"));

    List<CollectionCourse> collectionCourses =
        collection.isCreditBased()
            ? collectionCourseRepository.findByCollection_IdOrderByPositionAscWithCourse(
                collection.getId())
            : collectionCourseRepository.findByCollection_IdOrderByPositionAscWithCourseStatus(
                collection.getId(), PublishStatus.PUBLISHED);

    List<UUID> courseIds =
        collectionCourses.stream()
            .filter(c -> c.getCourse().getStatus() == PublishStatus.PUBLISHED)
            .map(cc -> cc.getCourse().getId())
            .toList();
    List<CourseInstructor> instructors =
        courseIds.isEmpty() ? List.of() : courseInstructorRepository.findByCourseIds(courseIds);

    LinkedHashSet<String> instructorNames =
        instructors.stream()
            .map(instructor -> instructor.getInstructor().getFullName())
            .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));

    Map<UUID, List<String>> prerequisiteTitlesByTemplateId =
        getPrerequisiteTitlesByTemplateId(
            collectionCourses.stream()
                .map(cc -> cc.getCourse().getTemplate().getId())
                .toList());

    List<CollectionCourseSummaryResponse> courses =
        collectionCourses.stream()
            .map(collectionCourse ->
                CollectionCourseSummaryResponse.builder()
                    .id(collectionCourse.getCourse().getId())
                    .title(
                        localizedContentService.text(
                            collectionCourse.getCourse().getTitle(),
                            collectionCourse.getCourse().getTitleEn()))
                    .slug(
                        collectionCourse.getCourse().getStatus() == PublishStatus.PUBLISHED
                            ? collectionCourse.getCourse().getSlug()
                            : null)
                    .available(collectionCourse.getCourse().getStatus() == PublishStatus.PUBLISHED)
                    .courseTemplateId(collectionCourse.getCourse().getTemplate().getId())
                    .credits(collectionCourse.getCourse().getCredits())
                    .thumbnailUrl(
                        assetUrlService.publicUrl(
                            collectionCourse.getCourse().getThumbnailObjectKey()))
                    .position(collectionCourse.getPosition())
                    .isMandatory(collectionCourse.getIsMandatory())
                    .termLabel(collectionCourse.getTermLabel())
                    .prerequisiteTitles(
                        prerequisiteTitlesByTemplateId.getOrDefault(
                            collectionCourse.getCourse().getTemplate().getId(), List.of()))
                    .build())
            .toList();

    return CollectionDetailsResponse.builder()
        .id(collection.getId())
        .programRequirements(
            collection.isCreditBased()
                ? programSnapshots.capture(collection, collectionCourses)
                : null)
        .title(localizedContentService.text(collection.getTitle(), collection.getTitleEn()))
        .slug(collection.getSlug())
        .collectionType(collection.getType())
        .thumbnailUrl(assetUrlService.publicUrl(collection.getThumbnailObjectKey()))
        .shortDescription(
            localizedContentService.text(
                collection.getShortDescription(), collection.getShortDescriptionEn()))
        .description(
            localizedContentService.text(
                collection.getDescription(), collection.getDescriptionEn()))
        .priceBdt(collection.getPriceBdt())
        .publishedAt(collection.getPublishedAt())
        .courseCount(courses.size())
        .instructorNames(instructorNames.stream().sorted().toList())
        .courses(courses)
        .build();
  }
}
