package com.gii.api.service.admin;

import com.gii.api.model.request.admin.CreateCollectionRequest;
import com.gii.api.model.request.admin.SetCollectionCoursesRequest;
import com.gii.api.model.request.admin.UpdateCollectionRequest;
import com.gii.api.model.response.InstructorSummaryResponse;
import com.gii.api.model.response.admin.AdminCollectionCourseResponse;
import com.gii.api.model.response.admin.AdminCollectionDetailResponse;
import com.gii.api.model.response.admin.AdminCollectionSummaryResponse;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.collection.Collection;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.collection.CollectionCourseId;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.user.InstructorProfile;
import com.gii.common.entity.user.User;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.user.InstructorProfileRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
public class AdminCollectionManagementService {

  private final CollectionRepository collectionRepository;
  private final CollectionCourseRepository collectionCourseRepository;
  private final CourseRepository courseRepository;
  private final com.gii.common.repository.course.CourseTemplateRepository templates;
  private final InstructorProfileRepository instructorProfileRepository;
  private final CurrentUserService currentUserService;
  private final AssetUrlService assetUrlService;
  private final com.gii.common.service.payment.ProgramSnapshotService programSnapshots;

  @Transactional(readOnly = true)
  public List<AdminCollectionSummaryResponse> list() {
    List<Collection> collections = collectionRepository.findAll();
    List<UUID> ids = collections.stream().map(Collection::getId).toList();
    Map<UUID, Integer> courseCountByCollectionId = new HashMap<>();
    if (!ids.isEmpty()) {
      for (CollectionCourse row : collectionCourseRepository.findByCollection_IdIn(ids)) {
        courseCountByCollectionId.merge(row.getCollection().getId(), 1, Integer::sum);
      }
    }
    return collections.stream()
        .map(c ->
            AdminCollectionSummaryResponse.builder()
                .collectionId(c.getId())
                .title(c.getTitle())
                .slug(c.getSlug())
                .collectionType(c.getType())
                .thumbnailUrl(assetUrlService.publicUrl(c.getThumbnailObjectKey()))
                .status(c.getStatus())
                .priceBdt(c.getPriceBdt())
                .courseCount(courseCountByCollectionId.getOrDefault(c.getId(), 0))
                .publishedAt(c.getPublishedAt())
                .createdAt(c.getCreatedAt())
                .build())
        .toList();
  }

  public AdminCollectionDetailResponse create(
      CreateCollectionRequest request, Authentication authentication) {
    User user = currentUserService.getCurrentUser(authentication);
    Collection collection =
        Collection.builder()
            .title(request.title().trim())
            .titleEn(request.titleEn())
            .slug(request.slug().trim())
            .type(request.collectionType())
            .thumbnailObjectKey(
                assetUrlService.normalizeThumbnailKey(request.thumbnailObjectKey(), "collections"))
            .shortDescription(request.shortDescription())
            .shortDescriptionEn(request.shortDescriptionEn())
            .description(request.description())
            .descriptionEn(request.descriptionEn())
            .priceBdt(request.priceBdt())
            .status(PublishStatus.DRAFT)
            .createdBy(user)
            .build();
    return toDetail(collectionRepository.save(collection));
  }

  @Transactional(readOnly = true)
  public AdminCollectionDetailResponse get(UUID collectionId) {
    Collection collection =
        collectionRepository
            .findById(collectionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection not found"));
    return toDetail(collection);
  }

  public AdminCollectionDetailResponse update(UUID collectionId, UpdateCollectionRequest request) {
    Collection collection =
        collectionRepository
            .findByIdForUpdate(collectionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection not found"));
    if (request.title() != null) {
      collection.setTitle(request.title().trim());
    }
    if (request.titleEn() != null) {
      collection.setTitleEn(request.titleEn().trim());
    }
    if (request.slug() != null) {
      collection.setSlug(request.slug().trim());
    }
    if (request.collectionType() != null) {
      collection.setType(request.collectionType());
    }
    if (request.thumbnailObjectKey() != null) {
      collection.setThumbnailObjectKey(
          assetUrlService.normalizeThumbnailKey(request.thumbnailObjectKey(), "collections"));
    }
    if (request.shortDescription() != null) {
      collection.setShortDescription(request.shortDescription());
    }
    if (request.shortDescriptionEn() != null) {
      collection.setShortDescriptionEn(request.shortDescriptionEn());
    }
    if (request.description() != null) {
      collection.setDescription(request.description());
    }
    if (request.descriptionEn() != null) {
      collection.setDescriptionEn(request.descriptionEn());
    }
    if (request.outcomes() != null) {
      collection.setOutcomes(request.outcomes());
    }
    if (request.outcomesEn() != null) {
      collection.setOutcomesEn(request.outcomesEn());
    }
    if (request.requirements() != null) {
      collection.setRequirements(request.requirements());
    }
    if (request.requirementsEn() != null) {
      collection.setRequirementsEn(request.requirementsEn());
    }
    if (request.priceBdt() != null) {
      collection.setPriceBdt(request.priceBdt());
    }
    if (request.featuredInstructorIds() != null) {
      collection.setFeaturedInstructorIds(request.featuredInstructorIds());
    }
    return toDetail(collectionRepository.save(collection));
  }

  public void publish(UUID collectionId) {
    Collection collection =
        collectionRepository
            .findByIdForUpdate(collectionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection not found"));
    List<CollectionCourse> includedCourses =
        collectionCourseRepository.findByCollection_IdOrderByPositionAscWithCourse(collectionId);
    if (includedCourses.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Collection must have at least one course before publishing");
    }
    validateProgram(collection, includedCourses);
    if (!collection.isCreditBased()
        && includedCourses.stream()
            .anyMatch(row ->
                (row.getCourse() == null
                        ? row.getTemplate().getStatus()
                        : row.getCourse().getStatus())
                    != PublishStatus.PUBLISHED)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Published collections may contain only published courses");
    }
    collection.setStatus(PublishStatus.PUBLISHED);
    collection.setPublishedAt(Instant.now());
    collectionRepository.save(collection);
  }

  public void unpublish(UUID collectionId) {
    Collection collection =
        collectionRepository
            .findByIdForUpdate(collectionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection not found"));
    collection.setStatus(PublishStatus.DRAFT);
    collectionRepository.save(collection);
  }

  public AdminCollectionDetailResponse setCourses(
      UUID collectionId, SetCollectionCoursesRequest request) {
    Collection collection =
        collectionRepository
            .findByIdForUpdate(collectionId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection not found"));

    if (collection.getStatus() == PublishStatus.PUBLISHED && !collection.isCreditBased()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Unpublish the collection before changing its courses");
    }
    HashSet<Integer> seenPositions = new HashSet<>();
    HashSet<UUID> seenCourses = new HashSet<>();
    for (SetCollectionCoursesRequest.Item item : request.items()) {
      if (item.position() == null || item.position() <= 0) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Position must be positive");
      }
      if (!seenPositions.add(item.position())) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate course positions");
      }
      if (!seenCourses.add(item.courseId())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Duplicate courses in collection");
      }
    }

    List<Course> courses =
        courseRepository.findAllById(
            request.items().stream().map(SetCollectionCoursesRequest.Item::courseId).toList());
    Map<UUID, Course> courseById = new HashMap<>();
    for (Course course : courses) {
      courseById.put(course.getId(), course);
    }
    var templateById = new HashMap<UUID, com.gii.common.entity.course.CourseTemplate>();
    for (var item : request.items()) {
      var offering = courseById.get(item.courseId());
      var definition =
          offering == null
              ? templates
                  .findById(item.courseId())
                  .orElseThrow(() ->
                      new ResponseStatusException(
                          HttpStatus.BAD_REQUEST, "Course blueprint not found"))
              : offering.getTemplate();
      if (offering == null && !collection.isCreditBased()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Direct course bundles require an actual offering; "
                + "credit-based programs can include planned blueprints");
      }
      templateById.put(item.courseId(), definition);
    }
    if (!collection.isCreditBased()
        && collection.getStatus() == PublishStatus.PUBLISHED
        && courses.stream().anyMatch(course -> course.getStatus() != PublishStatus.PUBLISHED)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Published collections may contain only published courses");
    }

    collectionCourseRepository.deleteAll(
        collectionCourseRepository.findByCollection_IdOrderByPositionAsc(collectionId));

    collectionCourseRepository.flush();

    List<CollectionCourse> newRows =
        request.items().stream()
            .map(item ->
                CollectionCourse.builder()
                    .id(
                        CollectionCourseId.builder()
                            .collectionId(collectionId)
                            .courseOfferingId(item.courseId())
                            .build())
                    .collection(collection)
                    .course(courseById.get(item.courseId()))
                    .template(templateById.get(item.courseId()))
                    .position(item.position())
                    .isMandatory(!Boolean.FALSE.equals(item.isMandatory()))
                    .termLabel(item.termLabel())
                    .curriculumSemester(
                        item.curriculumSemester() == null ? 1 : item.curriculumSemester())
                    .build())
            .toList();
    validateProgram(collection, newRows);
    collectionCourseRepository.saveAllAndFlush(newRows);
    return toDetail(collection);
  }

  private void validateProgram(Collection collection, List<CollectionCourse> courses) {
    try {
      programSnapshots.validate(programSnapshots.capture(collection, courses));
    } catch (com.gii.common.service.payment.EnrollmentPolicyViolationException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage(), exception);
    }
  }

  private AdminCollectionDetailResponse toDetail(Collection collection) {
    List<AdminCollectionCourseResponse> courses =
        collectionCourseRepository
            .findByCollection_IdOrderByPositionAscWithCourse(collection.getId())
            .stream()
            .map(row ->
                AdminCollectionCourseResponse.builder()
                    .courseId(
                        row.getCourse() == null
                            ? row.getTemplate().getId()
                            : row.getCourse().getId())
                    .courseTemplateId(row.getTemplate().getId())
                    .credits(row.getTemplate().getCredits())
                    .status(
                        (row.getCourse() == null
                            ? row.getTemplate().getStatus()
                            : row.getCourse().getStatus()))
                    .courseTitle(row.getTemplate().getTitle())
                    .courseSlug(row.getTemplate().getSlug())
                    .position(row.getPosition())
                    .isMandatory(row.getIsMandatory())
                    .termLabel(row.getTermLabel())
                    .curriculumSemester(row.getCurriculumSemester())
                    .build())
            .toList();
    return AdminCollectionDetailResponse.builder()
        .collectionId(collection.getId())
        .accessDurationMonths(collection.getAccessDurationMonths())
        .programRequirements(
            programSnapshots.capture(
                collection,
                collectionCourseRepository.findByCollection_IdOrderByPositionAscWithCourse(
                    collection.getId())))
        .title(collection.getTitle())
        .titleEn(collection.getTitleEn())
        .slug(collection.getSlug())
        .collectionType(collection.getType())
        .thumbnailObjectKey(collection.getThumbnailObjectKey())
        .thumbnailUrl(assetUrlService.publicUrl(collection.getThumbnailObjectKey()))
        .shortDescription(collection.getShortDescription())
        .shortDescriptionEn(collection.getShortDescriptionEn())
        .description(collection.getDescription())
        .descriptionEn(collection.getDescriptionEn())
        .outcomes(collection.getOutcomes())
        .outcomesEn(collection.getOutcomesEn())
        .requirements(collection.getRequirements())
        .requirementsEn(collection.getRequirementsEn())
        .priceBdt(collection.getPriceBdt())
        .featuredInstructors(resolveFeaturedInstructors(collection.getFeaturedInstructorIds()))
        .status(collection.getStatus())
        .publishedAt(collection.getPublishedAt())
        .createdAt(collection.getCreatedAt())
        .updatedAt(collection.getUpdatedAt())
        .courses(courses)
        .build();
  }

  private List<InstructorSummaryResponse> resolveFeaturedInstructors(List<UUID> instructorIds) {
    if (instructorIds == null || instructorIds.isEmpty()) {
      return List.of();
    }
    Map<UUID, InstructorProfile> profileById =
        instructorProfileRepository.findAllById(instructorIds).stream()
            .collect(
                java.util.stream.Collectors.toMap(
                    InstructorProfile::getUserId, profile -> profile));
    return instructorIds.stream()
        .map(profileById::get)
        .filter(java.util.Objects::nonNull)
        .map(profile ->
            InstructorSummaryResponse.builder()
                .id(profile.getUserId())
                .slug(profile.getUserId().toString())
                .fullName(profile.getUser().getFullName())
                .avatarUrl(profile.getPhotoUrl())
                .shortBio(profile.getAbout())
                .credentials(profile.getCredentialsText())
                .yearsExperience(profile.getYearsExperience())
                .build())
        .toList();
  }
}
