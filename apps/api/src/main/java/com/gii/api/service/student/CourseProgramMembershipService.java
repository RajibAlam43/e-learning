package com.gii.api.service.student;

import com.gii.api.model.response.academic.ProgramCreditProgressResponse;
import com.gii.api.model.response.academic.StudentProgramCurriculumResponse;
import com.gii.api.model.response.student.StudentCollectionDetailsResponse;
import com.gii.api.model.response.student.StudentCollectionSummaryResponse;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.collection.Collection;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.academic.AcademicAchievementRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.service.payment.ProgramSnapshotService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Academic association is derived from course enrollment history, never used for access grants. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseProgramMembershipService {
  private final CollectionRepository programs;
  private final CollectionCourseRepository curriculum;
  private final EnrollmentRepository enrollments;
  private final AcademicAchievementRepository achievements;
  private final ProgramSnapshotService snapshots;
  private final LocalizedContentService localized;
  private final AssetUrlService assets;

  public List<Collection> programs(UUID userId) {
    var templates =
        enrollments.findHistoryByUser(userId).stream()
            .map(e -> e.getCourse().getTemplate().getId())
            .collect(java.util.stream.Collectors.toSet());
    return programs.findAll().stream()
        .filter(p -> p.getStatus() == PublishStatus.PUBLISHED)
        .filter(p ->
            curriculum.findByCollection_IdOrderByPositionAsc(p.getId()).stream()
                .anyMatch(c -> templates.contains(c.getTemplate().getId())))
        .toList();
  }

  private Collection require(UUID userId, UUID id) {
    return programs(userId).stream()
        .filter(p -> p.getId().equals(id))
        .findFirst()
        .orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Program enrollment not found"));
  }

  private Instant enrolledAt(UUID userId, Collection program) {
    var ids =
        curriculum.findByCollection_IdOrderByPositionAsc(program.getId()).stream()
            .map(c -> c.getTemplate().getId())
            .collect(java.util.stream.Collectors.toSet());
    return enrollments.findHistoryByUser(userId).stream()
        .filter(e -> ids.contains(e.getCourse().getTemplate().getId()))
        .map(e -> e.getEnrolledAt())
        .min(Instant::compareTo)
        .orElseThrow();
  }

  public ProgramCreditProgressResponse progress(UUID userId, Collection program) {
    var rows = curriculum.findByCollection_IdOrderByPositionAsc(program.getId());
    var awards =
        achievements.findByUserIdOrderByAchievedAtDesc(userId).stream()
            .collect(
                java.util.stream.Collectors.toMap(
                    a -> a.getCourseTemplateId(), a -> a.getCredits(), BigDecimal::max));
    var mandatory = rows.stream().filter(r -> !Boolean.FALSE.equals(r.getIsMandatory())).toList();
    int complete =
        (int) mandatory.stream().filter(r -> awards.containsKey(r.getTemplate().getId())).count();
    var required =
        mandatory.stream()
            .filter(r -> awards.containsKey(r.getTemplate().getId()))
            .map(r -> awards.get(r.getTemplate().getId()).min(r.getTemplate().getCredits()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    var electives =
        rows.stream()
            .filter(r ->
                Boolean.FALSE.equals(r.getIsMandatory())
                    && awards.containsKey(r.getTemplate().getId()))
            .map(r -> awards.get(r.getTemplate().getId()).min(r.getTemplate().getCredits()))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .min(BigDecimal.valueOf(program.getElectiveCreditLimit()));
    var target =
        program.getRequiredCredits() == null
            ? rows.stream()
                .map(r -> r.getTemplate().getCredits())
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .intValue()
            : program.getRequiredCredits();
    return new ProgramCreditProgressResponse(
        target,
        required.add(electives),
        electives,
        program.getElectiveCreditLimit(),
        complete,
        mandatory.size(),
        complete == mandatory.size()
            && required.add(electives).compareTo(BigDecimal.valueOf(target)) >= 0);
  }

  public StudentCollectionSummaryResponse summary(UUID userId, Collection program) {
    var progress = progress(userId, program);
    return StudentCollectionSummaryResponse.builder()
        .collectionId(program.getId())
        .collectionName(localized.text(program.getTitle(), program.getTitleEn()))
        .collectionSlug(program.getSlug())
        .collectionType(program.getType())
        .thumbnailUrl(assets.publicUrl(program.getThumbnailObjectKey()))
        .progressPercentage(progress.completionPercentage())
        .courseCount(curriculum.findByCollection_IdOrderByPositionAsc(program.getId()).size())
        .enrollmentStatus(EnrollmentStatus.ACTIVE)
        .enrolledAt(enrolledAt(userId, program))
        .programPurchased(false)
        .programAccessActive(false)
        .build();
  }

  public StudentCollectionDetailsResponse details(UUID userId, UUID id) {
    var program = require(userId, id);
    var summary = summary(userId, program);
    return StudentCollectionDetailsResponse.builder()
        .collectionId(id)
        .collectionName(summary.collectionName())
        .collectionSlug(program.getSlug())
        .collectionType(program.getType())
        .thumbnailUrl(summary.thumbnailUrl())
        .progressPercentage(summary.progressPercentage())
        .courseCount(summary.courseCount())
        .enrollmentStatus(EnrollmentStatus.ACTIVE)
        .enrolledAt(summary.enrolledAt())
        .programPurchased(false)
        .programAccessActive(false)
        .courses(List.of())
        .build();
  }

  public StudentProgramCurriculumResponse curriculum(UUID userId, UUID id) {
    var program = require(userId, id);
    var rows = curriculum.findByCollection_IdOrderByPositionAsc(id);
    var history = enrollments.findHistoryByUser(userId);
    var awards =
        achievements.findByUserIdOrderByAchievedAtDesc(userId).stream()
            .collect(
                java.util.stream.Collectors.toMap(
                    a -> a.getCourseTemplateId(), a -> a.getCredits(), BigDecimal::max));
    var result =
        rows.stream()
            .map(row -> {
              var template = row.getTemplate();
              var owned =
                  history.stream()
                      .filter(e ->
                          e.getCourse().getTemplate().getId().equals(template.getId())
                              && e.getStatus() == EnrollmentStatus.ACTIVE
                              && (e.getExpiresAt() == null
                                  || e.getExpiresAt().isAfter(Instant.now())))
                      .findFirst()
                      .orElse(null);
              var offering = owned == null ? row.getCourse() : owned.getCourse();
              return new StudentProgramCurriculumResponse.AvailableProgramCourse(
                  offering == null ? template.getId() : offering.getId(),
                  template.getId(),
                  localized.text(template.getTitle(), template.getTitleEn()),
                  offering == null ? null : offering.getSlug(),
                  template.getCredits(),
                  template.getStatus(),
                  !Boolean.FALSE.equals(row.getIsMandatory()),
                  owned != null,
                  awards.get(template.getId()),
                  null,
                  List.of(),
                  awards.containsKey(template.getId())
                      || history.stream()
                          .anyMatch(e ->
                              e.getCourse().getTemplate().getId().equals(template.getId())
                                  && e.getCompletedAt() != null));
            })
            .toList();
    return new StudentProgramCurriculumResponse(
        snapshots.capture(program, rows),
        progress(userId, program),
        null,
        false,
        null,
        result,
        false);
  }
}
