package com.gii.api.service.academic;

import com.gii.api.model.request.academic.GuidedEnrollmentRequest;
import com.gii.api.model.response.academic.GuidedEnrollmentResponse;
import com.gii.api.model.response.academic.GuidedEnrollmentResponse.SkippedCourse;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.course.Course;
import com.gii.common.enums.ProgramRegistrationStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.SemesterCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.service.payment.CourseEnrollmentPolicyService;
import com.gii.common.service.payment.CoursePrerequisiteEligibilityService;
import com.gii.common.service.payment.CourseTimetableService;
import com.gii.common.service.payment.EnrollmentMutationLockService;
import com.gii.common.service.payment.EnrollmentPolicyViolationException;
import com.gii.common.service.payment.SemesterEnrollmentPolicyService;
import com.gii.common.service.payment.SemesterSelectionEnrollmentService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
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
@Transactional(readOnly = true)
public class GuidedEnrollmentService {
  private final CurrentUserService users;
  private final com.gii.common.repository.enrollment.EnrollmentRepository enrollments;
  private final SemesterEnrollmentRepository passes;
  private final SemesterCourseRegistrationRepository registrations;
  private final CollectionRepository programs;
  private final CollectionCourseRepository curriculum;
  private final CourseRepository offerings;
  private final CoursePrerequisiteEligibilityService credits;
  private final CourseEnrollmentPolicyService policy;
  private final CourseTimetableService timetable;
  private final SemesterEnrollmentPolicyService semesterPolicy;
  private final SemesterSelectionEnrollmentService selections;
  private final EnrollmentMutationLockService locks;
  private final LocalizedContentService localized;

  public GuidedEnrollmentResponse preview(GuidedEnrollmentRequest request, Authentication auth) {
    return plan(request, users.getCurrentUserId(auth), false);
  }

  @Transactional
  public GuidedEnrollmentResponse confirm(GuidedEnrollmentRequest request, Authentication auth) {
    UUID userId = users.getCurrentUserId(auth);
    locks.lock(userId);
    passes
        .findForUpdate(userId, request.semesterId())
        .orElseThrow(() -> conflict("Purchase this semester pass first."));
    var preview = plan(request, userId, false);
    var ids =
        preview.courses().stream().map(GuidedEnrollmentResponse.GuidedCourse::courseId).toList();
    if (request.expectedCourseIds() == null
        || !new HashSet<>(ids).equals(new HashSet<>(request.expectedCourseIds()))) {
      throw conflict(
          "Course availability changed. Review the updated assignment before enrolling.");
    }
    if (ids.isEmpty()) {
      return plan(request, userId, true);
    }
    ids.stream().sorted().forEach(id -> offerings.findByIdForUpdate(id).orElseThrow());
    var pass = passes.findForUpdate(userId, request.semesterId()).orElseThrow();
    try {
      selections.apply(
          pass,
          preview.courses().stream()
              .map(GuidedEnrollmentResponse.GuidedCourse::courseTemplateId)
              .collect(java.util.stream.Collectors.toSet()),
          ids,
          false);
    } catch (EnrollmentPolicyViolationException e) {
      throw conflict(e.getMessage());
    }
    for (var row :
        registrations.findBySemesterEnrollmentIdAndStatus(
            pass.getId(), ProgramRegistrationStatus.ACTIVE)) {
      if (ids.contains(row.getCourseId())) {
        row.setAutomaticallyAssigned(true);
        registrations.save(row);
      }
    }
    return new GuidedEnrollmentResponse(
        preview.semesterId(),
        preview.programId(),
        preview.programTitle(),
        preview.creditLimit(),
        preview.usedCredits().add(preview.plannedCredits()),
        preview.assignedCredits().add(preview.plannedCredits()),
        BigDecimal.ZERO,
        preview.remainingCredits().subtract(preview.plannedCredits()),
        preview.courses(),
        preview.skipped(),
        true);
  }

  private GuidedEnrollmentResponse plan(
      GuidedEnrollmentRequest request, UUID userId, boolean enrolled) {
    var pass =
        passes
            .findByUserIdAndSemesterId(userId, request.semesterId())
            .filter(p -> p.isActive())
            .orElseThrow(() -> conflict("Purchase this semester pass first."));
    try {
      semesterPolicy.validateRegistration(pass.getSemester(), Instant.now());
    } catch (EnrollmentPolicyViolationException e) {
      throw conflict(e.getMessage());
    }
    var program =
        programs
            .findById(request.programId())
            .filter(p -> p.getStatus() == PublishStatus.PUBLISHED)
            .orElseThrow(() -> conflict("Choose an available program."));
    var current =
        registrations.findBySemesterEnrollmentIdAndStatus(
            pass.getId(), ProgramRegistrationStatus.ACTIVE);
    var existing =
        current.stream()
            .map(r -> r.getCourseTemplateId())
            .collect(java.util.stream.Collectors.toSet());
    BigDecimal used =
        current.stream().map(r -> r.getCredits()).reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal assigned =
        current.stream()
            .filter(r -> r.isAutomaticallyAssigned())
            .map(r -> r.getCredits())
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    final BigDecimal budget =
        BigDecimal.valueOf(15)
            .subtract(assigned)
            .min(
                pass.getCreditLimit()
                    .subtract(used)
                    .subtract(selections.reserved(userId, pass.getId(), null)))
            .max(BigDecimal.ZERO);
    var rows =
        curriculum.findByCollection_IdOrderByPositionAscWithCourse(program.getId()).stream()
            .sorted(
                Comparator.comparing(CollectionCourse::getCurriculumSemester)
                    .thenComparing(r -> Boolean.FALSE.equals(r.getIsMandatory()))
                    .thenComparing(CollectionCourse::getPosition))
            .toList();
    BigDecimal electiveBudget = BigDecimal.valueOf(program.getElectiveCreditLimit());
    if (!program.isCreditBased()) {
      electiveBudget = BigDecimal.valueOf(100000);
    }
    for (var row : rows) {
      if (Boolean.FALSE.equals(row.getIsMandatory())
          && (existing.contains(row.getTemplate().getId())
              || credits.hasCredit(userId, row.getTemplate().getId()))) {
        electiveBudget =
            electiveBudget.subtract(row.getTemplate().getCredits()).max(BigDecimal.ZERO);
      }
    }
    var chosen = new ArrayList<Course>();
    final var result = new ArrayList<GuidedEnrollmentResponse.GuidedCourse>();
    var selectedRows = new ArrayList<CollectionCourse>();
    var candidateGroups = new ArrayList<List<Course>>();
    var availableGroups = new ArrayList<List<Course>>();
    var preferred = new java.util.HashMap<UUID, UUID>();
    for (var id :
        request.selectedCourseIds() == null ? List.<UUID>of() : request.selectedCourseIds()) {
      var offering =
          offerings.findById(id).orElseThrow(() -> conflict("Choose an available class time."));
      if (preferred.put(offering.getTemplate().getId(), id) != null) {
        throw conflict("Choose only one class time per course.");
      }
    }
    var skipped = new ArrayList<SkippedCourse>();
    var seen = new HashSet<UUID>();
    BigDecimal planned = BigDecimal.ZERO;
    for (var row : rows) {
      UUID templateId = row.getTemplate().getId();
      if (!seen.add(templateId)) {
        continue;
      }
      String title = localized.text(row.getTemplate().getTitle(), row.getTemplate().getTitleEn());
      if (credits.hasCredit(userId, templateId)) {
        skipped.add(
            new SkippedCourse(
                templateId, title, row.getCurriculumSemester(), "Credit already earned"));
        continue;
      }
      if (existing.contains(templateId)) {
        skipped.add(
            new SkippedCourse(templateId, title, row.getCurriculumSemester(), "Already enrolled"));
        continue;
      }
      boolean otherAccess =
          enrollments
              .findByUserIdAndTemplateIdAndStatus(
                  userId, templateId, com.gii.common.enums.EnrollmentStatus.ACTIVE)
              .stream()
              .anyMatch(e -> e.getExpiresAt() == null || e.getExpiresAt().isAfter(Instant.now()));
      if (otherAccess) {
        skipped.add(
            new SkippedCourse(
                templateId,
                title,
                row.getCurriculumSemester(),
                "Already accessible through another enrollment"));
        continue;
      }
      BigDecimal count = row.getTemplate().getCredits();
      if (count.compareTo(budget.subtract(planned)) > 0) {
        skipped.add(
            new SkippedCourse(
                templateId,
                title,
                row.getCurriculumSemester(),
                "Reserved for your own choices or exceeds the remaining assignment budget"));
        continue;
      }
      if (Boolean.FALSE.equals(row.getIsMandatory()) && count.compareTo(electiveBudget) > 0) {
        skipped.add(
            new SkippedCourse(
                templateId,
                title,
                row.getCurriculumSemester(),
                "Program elective allowance already covered"));
        continue;
      }
      var candidates = new ArrayList<Course>();
      String reason = "No available offering in this academic semester";
      for (var course :
          offerings.findByTemplateIdIn(List.of(templateId)).stream()
              .sorted(Comparator.comparing(Course::getSlug).thenComparing(Course::getId))
              .toList()) {
        if (course.getStudyMode() != StudyMode.SELF_PACED
            && (course.getSemester() == null
                || !course.getSemester().getId().equals(request.semesterId()))) {
          continue;
        }
        try {
          policy.validateCandidate(course, userId, Instant.now(), java.util.Set.of());
          candidates.add(course);
        } catch (EnrollmentPolicyViolationException e) {
          reason = e.getMessage();
        }
      }
      var allowed =
          candidates.stream()
              .filter(c ->
                  !preferred.containsKey(templateId) || preferred.get(templateId).equals(c.getId()))
              .toList();
      var attemptGroups = new ArrayList<>(candidateGroups);
      attemptGroups.add(allowed);
      var compatible = new ArrayList<Course>();
      if (allowed.isEmpty() || !compatible(attemptGroups, 0, compatible, new int[] {0})) {
        skipped.add(
            new SkippedCourse(
                templateId,
                title,
                row.getCurriculumSemester(),
                candidates.isEmpty()
                    ? reason
                    : "No compatible class timetable with the earlier selected courses"));
        continue;
      }
      candidateGroups.add(allowed);
      availableGroups.add(candidates);
      selectedRows.add(row);
      chosen = compatible;
      planned = planned.add(count);
      if (Boolean.FALSE.equals(row.getIsMandatory())) {
        electiveBudget = electiveBudget.subtract(count);
      }
    }
    if (!chosen.stream().map(Course::getId).toList().containsAll(preferred.values())) {
      throw conflict(
          "A selected class time is unavailable or conflicts with another course. "
              + "Review the assignment and choose again.");
    }
    final var finalChosen = chosen;
    for (int i = 0; i < chosen.size(); i++) {
      var selected = chosen.get(i);
      var row = selectedRows.get(i);
      result.add(
          new GuidedEnrollmentResponse.GuidedCourse(
              selected.getId(),
              row.getTemplate().getId(),
              localized.text(row.getTemplate().getTitle(), row.getTemplate().getTitleEn()),
              selected.getSlug(),
              row.getTemplate().getCredits(),
              row.getCurriculumSemester(),
              selected.getTimezone(),
              selected.getWeeklyTimetable(),
              availableGroups.get(i).stream()
                  .filter(candidate ->
                      finalChosen.stream()
                          .filter(other ->
                              !other.getTemplate().getId().equals(candidate.getTemplate().getId()))
                          .noneMatch(other -> timetable.overlaps(candidate, other, Instant.now())))
                  .map(candidate ->
                      new GuidedEnrollmentResponse.GuidedOffering(
                          candidate.getId(),
                          candidate.getTimezone(),
                          candidate.getWeeklyTimetable()))
                  .toList()));
    }
    return new GuidedEnrollmentResponse(
        request.semesterId(),
        request.programId(),
        localized.text(program.getTitle(), program.getTitleEn()),
        pass.getCreditLimit(),
        used,
        assigned,
        planned,
        pass.getCreditLimit().subtract(used).max(BigDecimal.ZERO),
        result,
        skipped,
        enrolled);
  }

  private boolean compatible(
      List<List<Course>> groups, int index, List<Course> chosen, int[] visits) {
    if (index == groups.size()) {
      return true;
    }
    if (++visits[0] > 25000) {
      return false;
    }
    for (var candidate : groups.get(index)) {
      if (chosen.stream().anyMatch(other -> timetable.overlaps(candidate, other, Instant.now()))) {
        continue;
      }
      chosen.add(candidate);
      if (compatible(groups, index + 1, chosen, visits)) {
        return true;
      }
      chosen.removeLast();
    }
    return false;
  }

  private ResponseStatusException conflict(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }
}
