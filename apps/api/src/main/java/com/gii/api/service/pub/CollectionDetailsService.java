package com.gii.api.service.pub;

import com.gii.api.model.response.CollectionCourseSummaryResponse;
import com.gii.api.model.response.CollectionDetailsResponse;
import com.gii.api.model.response.CourseProgramRef;
import com.gii.api.model.response.CourseSectionResponse;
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
import com.gii.common.repository.course.CourseSectionRepository;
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

  private final com.gii.common.repository.live.LiveClassRepository offeringLiveClasses;
  private final CollectionRepository collectionRepository;
  private final CollectionCourseRepository collectionCourseRepository;
  private final CourseInstructorRepository courseInstructorRepository;
  private final InstructorProfileRepository instructorProfileRepository;
  private final CoursePrerequisiteRepository coursePrerequisiteRepository;
  private final CourseTemplateRepository courseTemplateRepository;
  private final CourseRepository courseRepository;
  private final CourseSectionRepository courseSectionRepository;
  private final com.gii.common.service.payment.CourseEnrollmentPolicyService enrollmentPolicy;
  private final com.gii.common.service.payment.CourseTimetableService timetable;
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
            .filter(
                c -> c.getCourse() != null && c.getCourse().getStatus() == PublishStatus.PUBLISHED)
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
            collectionCourses.stream().map(cc -> cc.getTemplate().getId()).toList());

    var offeringsByTemplate =
        publicOfferings(
            collectionCourses.stream().map(c -> c.getTemplate().getId()).distinct().toList());
    var templateIds =
        collectionCourses.stream().map(c -> c.getTemplate().getId()).distinct().toList();
    var sectionsByTemplate =
        templateIds.isEmpty()
            ? Map.<UUID, List<CourseSectionResponse>>of()
            : courseSectionRepository
                .findByTemplateIdInAndCourseIsNullOrderByPositionAsc(templateIds)
                .stream()
                .collect(
                    Collectors.groupingBy(
                        section -> section.getTemplate().getId(),
                        Collectors.mapping(
                            section ->
                                CourseSectionResponse.builder()
                                    .id(section.getId())
                                    .title(
                                        localizedContentService.text(
                                            section.getTitle(), section.getTitleEn()))
                                    .position(section.getPosition())
                                    .build(),
                            Collectors.toList())));
    List<CollectionCourseSummaryResponse> courses =
        collectionCourses.stream()
            .collect(
                java.util.stream.Collectors.toMap(
                    c -> c.getTemplate().getId(),
                    c -> c,
                    (first, duplicate) -> first,
                    java.util.LinkedHashMap::new))
            .values()
            .stream()
            .map(collectionCourse ->
                CollectionCourseSummaryResponse.builder()
                    .studyMode(collectionCourse.getTemplate().getStudyMode())
                    .id(collectionCourse.getTemplate().getId())
                    .title(
                        localizedContentService.text(
                            collectionCourse.getTemplate().getTitle(),
                            collectionCourse.getTemplate().getTitleEn()))
                    .slug(null)
                    .available(
                        !offeringsByTemplate
                            .getOrDefault(collectionCourse.getTemplate().getId(), List.of())
                            .isEmpty())
                    .enrollable(
                        offeringsByTemplate
                            .getOrDefault(collectionCourse.getTemplate().getId(), List.of())
                            .stream()
                            .anyMatch(
                                com.gii.api.model.response.CourseOfferingSummaryResponse
                                    ::enrollable))
                    .courseTemplateId(collectionCourse.getTemplate().getId())
                    .credits(collectionCourse.getTemplate().getCredits())
                    .thumbnailUrl(
                        assetUrlService.publicUrl(
                            collectionCourse.getTemplate().getThumbnailObjectKey()))
                    .position(collectionCourse.getPosition())
                    .isMandatory(collectionCourse.getIsMandatory())
                    .termLabel(collectionCourse.getTermLabel())
                    .prerequisiteTitles(
                        prerequisites
                            .titlesByTemplateId()
                            .getOrDefault(collectionCourse.getTemplate().getId(), List.of()))
                    .prerequisiteCourses(
                        prerequisites
                            .coursesByTemplateId()
                            .getOrDefault(collectionCourse.getTemplate().getId(), List.of()))
                    .shortDescription(
                        localizedContentService.text(
                            collectionCourse.getTemplate().getShortDescription(),
                            collectionCourse.getTemplate().getShortDescriptionEn()))
                    .description(
                        localizedContentService.text(
                            collectionCourse.getTemplate().getDescription(),
                            collectionCourse.getTemplate().getDescriptionEn()))
                    .lessonCount(collectionCourse.getTemplate().getLessonCount())
                    .videoCount(collectionCourse.getTemplate().getVideoCount())
                    .quizCount(collectionCourse.getTemplate().getQuizCount())
                    .liveSessionCount(collectionCourse.getTemplate().getLiveSessionCount())
                    .recordedHoursCount(collectionCourse.getTemplate().getRecordedHoursCount())
                    .sections(
                        sectionsByTemplate.getOrDefault(
                            collectionCourse.getTemplate().getId(), List.of()))
                    .offerings(
                        offeringsByTemplate.getOrDefault(
                            collectionCourse.getTemplate().getId(), List.of()))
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

  private java.util.Map<UUID, List<com.gii.api.model.response.CourseOfferingSummaryResponse>>
      publicOfferings(List<UUID> templateIds) {
    if (templateIds.isEmpty()) {
      return java.util.Map.of();
    }
    var offerings =
        courseRepository.findByTemplateIdIn(templateIds).stream()
            .filter(c -> c.getStatus() == PublishStatus.PUBLISHED)
            .sorted(
                java.util.Comparator.comparing(com.gii.common.entity.course.Course::getCreatedAt)
                    .reversed())
            .toList();
    if (offerings.isEmpty()) {
      return java.util.Map.of();
    }
    var ids = offerings.stream().map(com.gii.common.entity.course.Course::getId).toList();
    var instructors =
        courseInstructorRepository.findByCourseIds(ids).stream()
            .collect(
                java.util.stream.Collectors.groupingBy(
                    i -> i.getCourse().getId(),
                    java.util.stream.Collectors.mapping(
                        i -> i.getInstructor().getFullName(),
                        java.util.stream.Collectors.toList())));
    var times =
        offeringLiveClasses
            .findByCourseIdInAndStatusInOrderByStartsAtAsc(
                ids,
                List.of(
                    com.gii.common.enums.LiveClassStatus.SCHEDULED,
                    com.gii.common.enums.LiveClassStatus.LIVE,
                    com.gii.common.enums.LiveClassStatus.COMPLETED))
            .stream()
            .collect(
                java.util.stream.Collectors.groupingBy(
                    l -> l.getCourse().getId(),
                    java.util.stream.Collectors.mapping(
                        l ->
                            new com.gii.api.model.response.CourseOfferingSummaryResponse.ClassTime(
                                l.getStartsAt(), l.getEndsAt()),
                        java.util.stream.Collectors.toList())));
    var result =
        new java.util.LinkedHashMap<
            UUID, List<com.gii.api.model.response.CourseOfferingSummaryResponse>>();
    offerings.forEach(c ->
        result
            .computeIfAbsent(c.getTemplate().getId(), ignored -> new java.util.ArrayList<>())
            .add(
                new com.gii.api.model.response.CourseOfferingSummaryResponse(
                    c.getId(),
                    localizedContentService.text(c.getTitle(), c.getTitleEn()),
                    c.getSlug(),
                    c.getPriceBdt(),
                    c.getStudyMode(),
                    c.getSemester() == null ? null : c.getSemester().getName(),
                    c.getStartsAt(),
                    c.getEndsAt(),
                    c.getTimezone(),
                    enrollmentPolicy.isEnrollable(c, java.time.Instant.now()),
                    instructors.getOrDefault(c.getId(), List.of()),
                    c.getWeeklyTimetable() != null && !c.getWeeklyTimetable().isEmpty()
                        ? timetable
                            .periods(
                                c,
                                c.getStartsAt() != null
                                        && c.getStartsAt().isAfter(java.time.Instant.now())
                                    ? c.getStartsAt()
                                    : java.time.Instant.now(),
                                c.getEndsAt() != null
                                    ? c.getEndsAt()
                                    : java.time.Instant.now().plusSeconds(86400L * 90))
                            .stream()
                            .limit(12)
                            .map(p ->
                                new com.gii.api.model.response.CourseOfferingSummaryResponse
                                    .ClassTime(p.startsAt(), p.endsAt()))
                            .toList()
                        : times.getOrDefault(c.getId(), List.of()).stream().limit(12).toList())));
    return result;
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
            .filter(profile ->
                Boolean.TRUE.equals(profile.getIsPublic())
                    && profile.getUser().getStatus() == UserStatus.ACTIVE)
            .collect(Collectors.toMap(InstructorProfile::getUserId, profile -> profile));
    return instructorIds.stream()
        .map(profileById::get)
        .filter(java.util.Objects::nonNull)
        .map(profile ->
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
