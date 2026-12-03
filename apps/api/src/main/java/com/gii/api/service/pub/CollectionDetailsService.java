package com.gii.api.service.pub;

import com.gii.api.model.response.CollectionCourseSummaryResponse;
import com.gii.api.model.response.CollectionDetailsResponse;
import com.gii.api.model.response.CourseProgramRef;
import com.gii.api.model.response.InstructorSummaryResponse;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.academic.CoursePrerequisite;
import com.gii.common.entity.collection.Collection;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.course.CourseInstructor;
import com.gii.common.entity.user.InstructorProfile;
import com.gii.common.entity.user.User;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.UserStatus;
import com.gii.common.repository.academic.CoursePrerequisiteRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.course.CourseInstructorRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.course.CourseTemplateRepository;
import com.gii.common.repository.user.InstructorProfileRepository;
import java.util.Comparator;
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
  private final InstructorProfileRepository instructorProfileRepository;
  private final CoursePrerequisiteRepository coursePrerequisiteRepository;
  private final CourseTemplateRepository courseTemplateRepository;
  private final CourseRepository courseRepository;
  private final com.gii.common.service.payment.CourseEnrollmentPolicyService enrollmentPolicy;
  private final AssetUrlService assetUrlService;
  private final LocalizedContentService localizedContentService;
  private final com.gii.common.service.payment.ProgramSnapshotService programSnapshots;

  private record PrerequisiteMaps(
      Map<UUID, List<String>> titlesByTemplateId,
      Map<UUID, List<CourseProgramRef>> coursesByTemplateId) {}

  private PrerequisiteMaps getPrerequisitesByTemplateId(List<UUID> templateIds) {
    if (templateIds.isEmpty()) {
      return new PrerequisiteMaps(Map.of(), Map.of());
    }
    List<CoursePrerequisite> links =
        coursePrerequisiteRepository.findByCourseTemplateIdIn(templateIds);
    if (links.isEmpty()) {
      return new PrerequisiteMaps(Map.of(), Map.of());
    }
    List<UUID> prerequisiteTemplateIds =
        links.stream().map(CoursePrerequisite::getPrerequisiteTemplateId).distinct().toList();
    Map<UUID, String> titleByTemplateId =
        courseTemplateRepository.findAllById(prerequisiteTemplateIds).stream()
            .collect(
                Collectors.toMap(
                    template -> template.getId(),
                    template ->
                        localizedContentService.text(template.getTitle(), template.getTitleEn())));
    // Only a PUBLISHED offering of the prerequisite template can be linked to; a template
    // with no published offering yet still shows its title, just without a link.
    Map<UUID, CourseProgramRef> courseRefByTemplateId =
        courseRepository.findByTemplateIdIn(prerequisiteTemplateIds).stream()
            .filter(course -> course.getStatus() == PublishStatus.PUBLISHED)
            .collect(
                Collectors.toMap(
                    course -> course.getTemplate().getId(),
                    course ->
                        CourseProgramRef.builder()
                            .id(course.getId())
                            .title(
                                localizedContentService.text(
                                    course.getTitle(), course.getTitleEn()))
                            .slug(course.getSlug())
                            .build(),
                    (a, b) -> a));
    Map<UUID, List<String>> titlesByTemplateId =
        links.stream()
            .collect(
                Collectors.groupingBy(
                    CoursePrerequisite::getCourseTemplateId,
                    Collectors.mapping(
                        link -> titleByTemplateId.get(link.getPrerequisiteTemplateId()),
                        Collectors.toList())));
    Map<UUID, List<CourseProgramRef>> coursesByTemplateId =
        links.stream()
            .collect(
                Collectors.groupingBy(
                    CoursePrerequisite::getCourseTemplateId,
                    Collectors.mapping(
                        link -> courseRefByTemplateId.get(link.getPrerequisiteTemplateId()),
                        Collectors.collectingAndThen(
                            Collectors.toList(),
                            refs -> refs.stream().filter(java.util.Objects::nonNull).toList()))));
    return new PrerequisiteMaps(titlesByTemplateId, coursesByTemplateId);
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

    List<InstructorSummaryResponse> instructorSummaries =
        instructors.stream()
            .map(CourseInstructor::getInstructor)
            .collect(
                Collectors.toMap(
                    User::getId, user -> user, (a, b) -> a, java.util.LinkedHashMap::new))
            .values()
            .stream()
            .map(this::toInstructorSummaryResponse)
            .sorted(Comparator.comparing(InstructorSummaryResponse::fullName))
            .toList();

    PrerequisiteMaps prerequisites =
        getPrerequisitesByTemplateId(
            collectionCourses.stream().map(cc -> cc.getCourse().getTemplate().getId()).toList());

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
                    .enrollable(
                        enrollmentPolicy.isEnrollable(
                            collectionCourse.getCourse(), java.time.Instant.now()))
                    .courseTemplateId(collectionCourse.getCourse().getTemplate().getId())
                    .credits(collectionCourse.getCourse().getCredits())
                    .thumbnailUrl(
                        assetUrlService.publicUrl(
                            collectionCourse.getCourse().getThumbnailObjectKey()))
                    .position(collectionCourse.getPosition())
                    .isMandatory(collectionCourse.getIsMandatory())
                    .termLabel(collectionCourse.getTermLabel())
                    .prerequisiteTitles(
                        prerequisites
                            .titlesByTemplateId()
                            .getOrDefault(
                                collectionCourse.getCourse().getTemplate().getId(), List.of()))
                    .prerequisiteCourses(
                        prerequisites
                            .coursesByTemplateId()
                            .getOrDefault(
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
        .outcomes(
            localizedContentService.list(collection.getOutcomes(), collection.getOutcomesEn()))
        .requirements(
            localizedContentService.list(
                collection.getRequirements(), collection.getRequirementsEn()))
        .priceBdt(collection.getPriceBdt())
        .publishedAt(collection.getPublishedAt())
        .courseCount(courses.size())
        .instructorNames(instructorNames.stream().sorted().toList())
        .instructors(instructorSummaries)
        .featuredInstructors(resolveFeaturedInstructors(collection.getFeaturedInstructorIds()))
        .courses(courses)
        .build();
  }

  private InstructorSummaryResponse toInstructorSummaryResponse(User instructor) {
    return InstructorSummaryResponse.builder()
        .id(instructor.getId())
        .fullName(instructor.getFullName())
        .avatarUrl(null)
        .shortBio(null)
        .credentials(null)
        .build();
  }

  private List<InstructorSummaryResponse> resolveFeaturedInstructors(List<UUID> instructorIds) {
    if (instructorIds == null || instructorIds.isEmpty()) {
      return List.of();
    }
    Map<UUID, InstructorProfile> profileById =
        instructorProfileRepository.findAllById(instructorIds).stream()
            .filter(
                profile ->
                    Boolean.TRUE.equals(profile.getIsPublic())
                        && profile.getUser().getStatus() == UserStatus.ACTIVE)
            .collect(Collectors.toMap(InstructorProfile::getUserId, profile -> profile));
    return instructorIds.stream()
        .map(profileById::get)
        .filter(java.util.Objects::nonNull)
        .map(
            profile ->
                InstructorSummaryResponse.builder()
                    .id(profile.getUserId())
                    .slug(profile.getUserId().toString())
                    .fullName(profile.getUser().getFullName())
                    .avatarUrl(profile.getPhotoUrl())
                    .shortBio(localizedContentService.text(profile.getAbout(), profile.getAboutEn()))
                    .credentials(
                        localizedContentService.text(
                            profile.getCredentialsText(), profile.getCredentialsTextEn()))
                    .yearsExperience(profile.getYearsExperience())
                    .build())
        .toList();
  }
}
