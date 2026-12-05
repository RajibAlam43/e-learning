package com.gii.api.service.academic;

import com.gii.api.model.response.CourseOfferingSummaryResponse;
import com.gii.api.model.response.academic.SemesterCourseResponse;
import com.gii.api.model.response.academic.SemesterEnrollmentResponse;
import com.gii.api.model.response.academic.SemesterResponse;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.academic.SemesterCourseRegistration;
import com.gii.common.entity.academic.SemesterEnrollment;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.ProgramRegistrationStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.SemesterCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.academic.SemesterRepository;
import com.gii.common.repository.course.CourseInstructorRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.live.LiveClassRepository;
import com.gii.common.service.payment.CourseEnrollmentPolicyService;
import com.gii.common.service.payment.EnrollmentMutationLockService;
import com.gii.common.service.payment.EnrollmentPolicyViolationException;
import com.gii.common.service.payment.ProgramCourseAccessService;
import com.gii.common.service.payment.SemesterEnrollmentPolicyService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class SemesterEnrollmentService {
  private final SemesterRepository semesters;
  private final SemesterEnrollmentRepository passes;
  private final SemesterCourseRegistrationRepository registrations;
  private final CourseRepository courses;
  private final EnrollmentRepository enrollments;
  private final CourseEnrollmentPolicyService coursePolicy;
  private final com.gii.common.service.payment.CourseTimetableService timetable;
  private final SemesterEnrollmentPolicyService semesterPolicy;
  private final EnrollmentMutationLockService mutationLock;
  private final ProgramCourseAccessService access;
  private final CourseInstructorRepository instructors;
  private final LiveClassRepository liveClasses;
  private final LocalizedContentService localized;
  private final AssetUrlService assets;

  @Transactional(readOnly = true)
  public List<SemesterResponse> publicSemesters() {
    Instant now = Instant.now();
    return semesters.findAllByOrderByStartsAtDesc().stream()
        .filter(s -> s.isEnrollmentEnabled() && now.isBefore(s.getEndsAt()))
        .map(SemesterResponse::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<SemesterEnrollmentResponse> list(UUID userId) {
    return passes.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::response).toList();
  }

  @Transactional(readOnly = true)
  public List<SemesterCourseResponse> availableCourses(UUID userId, UUID semesterId) {
    return availableCourses(userId, semesterId, false);
  }

  @Transactional(readOnly = true)
  public List<SemesterCourseResponse> availableCourses(
      UUID userId, UUID semesterId, boolean admin) {
    var pass = userId == null ? null : requirePass(userId, semesterId, false);
    if (pass == null
        && semesters.findById(semesterId).filter(s -> s.isEnrollmentEnabled()).isEmpty()) {
      throw notFound("Semester not found");
    }
    var selected =
        pass == null
            ? List.<SemesterCourseRegistration>of()
            : registrations.findBySemesterEnrollmentIdAndStatus(
                pass.getId(), ProgramRegistrationStatus.ACTIVE);
    var eligible = courses.findSemesterEligibleCourses(semesterId);
    var ids = eligible.stream().map(Course::getId).toList();
    var teachers =
        ids.isEmpty()
            ? java.util.Map.<UUID, List<String>>of()
            : instructors.findByCourseIds(ids).stream()
                .collect(
                    Collectors.groupingBy(
                        i -> i.getCourse().getId(),
                        Collectors.mapping(
                            i -> i.getInstructor().getFullName(), Collectors.toList())));
    var times =
        ids.isEmpty()
            ? java.util.Map.<UUID, List<CourseOfferingSummaryResponse.ClassTime>>of()
            : liveClasses
                .findByCourseIdInAndStatusInOrderByStartsAtAsc(
                    ids,
                    List.of(
                        com.gii.common.enums.LiveClassStatus.SCHEDULED,
                        com.gii.common.enums.LiveClassStatus.LIVE))
                .stream()
                .collect(
                    Collectors.groupingBy(
                        l -> l.getCourse().getId(),
                        Collectors.mapping(
                            l ->
                                new CourseOfferingSummaryResponse.ClassTime(
                                    l.getStartsAt(), l.getEndsAt()),
                            Collectors.toList())));
    BigDecimal selectedCredits = usedCredits(selected);
    Instant now = Instant.now();
    return eligible.stream()
        .map(course -> {
          boolean chosen = selected.stream().anyMatch(r -> r.getCourseId().equals(course.getId()));
          boolean replacing =
              selected.stream()
                  .anyMatch(r -> r.getCourseTemplateId().equals(course.getTemplate().getId()));
          String reason = null;
          if (pass != null && !pass.isActive()) {
            reason = "Semester enrollment is inactive";
          } else if (pass != null && !admin && !registrationOpen(pass, now)) {
            reason = "Semester registration is closed";
          } else if (pass != null
              && !chosen
              && !replacing
              && selectedCredits.add(course.getCredits()).compareTo(pass.getCreditLimit()) > 0) {
            reason = "This course exceeds your remaining semester credits";
          }
          if (reason == null && !chosen && pass != null) {
            if (hasOtherAccess(userId, course, now, selected)) {
              reason = "You already have access to this course";
            } else {
              try {
                coursePolicy.validateManualAdmission(
                    course,
                    userId,
                    now,
                    admin,
                    false,
                    false,
                    selected.stream()
                        .filter(r -> r.getCourseTemplateId().equals(course.getTemplate().getId()))
                        .map(SemesterCourseRegistration::getCourseId)
                        .collect(java.util.stream.Collectors.toSet()));
              } catch (EnrollmentPolicyViolationException e) {
                reason = e.getMessage();
              }
            }
          }
          if (pass == null && !coursePolicy.isEnrollable(course, now)) {
            reason = "Enrollment is not yet open for this course";
          }
          return new SemesterCourseResponse(
              course.getId(),
              course.getTemplate().getId(),
              localized.text(course.getTitle(), course.getTitleEn()),
              course.getSlug(),
              assets.publicUrl(course.getThumbnailObjectKey()),
              course.getStudyMode(),
              course.getCredits(),
              course.getTimezone(),
              teachers.getOrDefault(course.getId(), List.of()),
              course.getWeeklyTimetable() != null && !course.getWeeklyTimetable().isEmpty()
                  ? timetable
                      .periods(
                          course,
                          Instant.now(),
                          course.getEndsAt() == null
                              ? Instant.now().plusSeconds(86400L * 90)
                              : course.getEndsAt())
                      .stream()
                      .limit(12)
                      .map(p ->
                          new CourseOfferingSummaryResponse.ClassTime(p.startsAt(), p.endsAt()))
                      .toList()
                  : times.getOrDefault(course.getId(), List.of()),
              chosen,
              reason == null,
              reason);
        })
        .toList();
  }

  public SemesterEnrollmentResponse register(
      UUID userId, UUID semesterId, UUID courseId, UUID actorId, boolean admin, String reason) {
    mutationLock.lock(userId);
    var pass = requirePass(userId, semesterId, true);
    if (!pass.isActive()) {
      throw conflict("Semester enrollment is inactive or has been refunded");
    }
    var selections =
        registrations.findBySemesterEnrollmentIdAndStatus(
            pass.getId(), ProgramRegistrationStatus.ACTIVE);
    var target = courses.findById(courseId).orElseThrow(() -> notFound("Course not found"));
    var previous =
        selections.stream()
            .filter(r -> r.getCourseTemplateId().equals(target.getTemplate().getId()))
            .findFirst()
            .orElse(null);
    if (previous != null && previous.getCourseId().equals(courseId)) {
      return response(pass);
    }
    if (admin) {
      requireReason(reason);
    } else {
      requireWindow(pass);
    }
    java.util.stream.Stream.concat(
            java.util.stream.Stream.of(courseId),
            previous == null
                ? java.util.stream.Stream.empty()
                : java.util.stream.Stream.of(previous.getCourseId()))
        .distinct()
        .sorted()
        .forEach(id -> courses.findByIdForUpdate(id).orElseThrow());
    var course = courses.findById(courseId).orElseThrow();
    if (course.getStudyMode() != StudyMode.SELF_PACED
        && (course.getSemester() == null || !course.getSemester().getId().equals(semesterId))) {
      throw conflict("Choose a cohort in this semester or a self-paced course");
    }
    BigDecimal credits = previous == null ? course.getCredits() : previous.getCredits();
    BigDecimal selectedCredits = usedCredits(selections);
    BigDecimal replacementCredits = previous == null ? BigDecimal.ZERO : previous.getCredits();
    if (selectedCredits.subtract(replacementCredits).add(credits).compareTo(pass.getCreditLimit())
        > 0) {
      throw conflict("This course exceeds your remaining semester credits");
    }
    Instant now = Instant.now();
    if (hasOtherAccess(userId, course, now, selections)) {
      throw conflict("You already have active access to this course");
    }
    try {
      coursePolicy.validateManualAdmission(
          course,
          userId,
          now,
          admin,
          false,
          false,
          previous == null ? java.util.Set.of() : java.util.Set.of(previous.getCourseId()));
    } catch (EnrollmentPolicyViolationException e) {
      throw conflict(e.getMessage());
    }
    if (previous != null) {
      withdrawRecord(previous, actorId, admin ? reason : "Changed course offering", now);
    }
    var enrollment = enrollments.findByUserIdAndCourseIdForUpdate(userId, courseId).orElse(null);
    if (enrollment == null) {
      enrollment =
          enrollments.saveAndFlush(
              Enrollment.builder()
                  .user(pass.getUser())
                  .course(course)
                  .status(EnrollmentStatus.REVOKED)
                  .enrolledAt(now)
                  .build());
    }
    access.prepare(enrollment, now);
    enrollment.setEnrolledAt(now);
    registrations.saveAndFlush(
        SemesterCourseRegistration.builder()
            .semesterEnrollment(pass)
            .courseTemplateId(course.getTemplate().getId())
            .courseId(courseId)
            .credits(credits)
            .enrollment(enrollment)
            .status(ProgramRegistrationStatus.ACTIVE)
            .registeredBy(actorId)
            .accessExpiresAt(coursePolicy.calculateExpiry(course, now))
            .build());
    access.refresh(enrollment, now);
    return response(pass);
  }

  public SemesterEnrollmentResponse withdraw(
      UUID userId,
      UUID semesterId,
      UUID registrationId,
      UUID actorId,
      boolean admin,
      String reason) {
    mutationLock.lock(userId);
    var pass = requirePass(userId, semesterId, true);
    var registration =
        registrations
            .findById(registrationId)
            .filter(r -> r.getSemesterEnrollment().getId().equals(pass.getId()))
            .orElseThrow(() -> notFound("Course registration not found"));
    if (registration.getStatus() == ProgramRegistrationStatus.WITHDRAWN) {
      return response(pass);
    }
    if (!pass.isActive()) {
      throw conflict("Semester enrollment is inactive or has been refunded");
    }
    if (admin) {
      requireReason(reason);
    } else {
      requireWindow(pass);
    }
    courses.findByIdForUpdate(registration.getCourseId()).orElseThrow();
    enrollments.findByUserIdAndCourseIdForUpdate(userId, registration.getCourseId()).orElseThrow();
    withdrawRecord(registration, actorId, admin ? reason : "Student withdrawal", Instant.now());
    return response(pass);
  }

  private void withdrawRecord(
      SemesterCourseRegistration registration, UUID actor, String reason, Instant now) {
    if (registration.getEnrollment().getCompletedAt() != null) {
      throw conflict("A completed course cannot be withdrawn");
    }
    registration.setStatus(ProgramRegistrationStatus.WITHDRAWN);
    registration.setWithdrawnAt(now);
    registration.setWithdrawnBy(actor);
    registration.setWithdrawalReason(reason.trim());
    registrations.saveAndFlush(registration);
    access.refresh(registration.getEnrollment(), now);
  }

  private boolean hasOtherAccess(
      UUID userId, Course course, Instant now, List<SemesterCourseRegistration> selected) {
    var ownSelectionIds = selected.stream().map(SemesterCourseRegistration::getCourseId).toList();
    return enrollments
        .findByUserIdAndTemplateIdAndStatus(
            userId, course.getTemplate().getId(), EnrollmentStatus.ACTIVE)
        .stream()
        .anyMatch(e ->
            !ownSelectionIds.contains(e.getCourse().getId())
                && (e.getExpiresAt() == null || e.getExpiresAt().isAfter(now)));
  }

  private SemesterEnrollment requirePass(UUID userId, UUID semesterId, boolean lock) {
    return (lock
            ? passes.findForUpdate(userId, semesterId)
            : passes.findByUserIdAndSemesterId(userId, semesterId))
        .orElseThrow(() -> notFound("Semester enrollment not found"));
  }

  private void requireWindow(SemesterEnrollment pass) {
    try {
      semesterPolicy.validateRegistration(pass.getSemester(), Instant.now());
    } catch (EnrollmentPolicyViolationException e) {
      throw conflict(e.getMessage());
    }
  }

  private boolean registrationOpen(SemesterEnrollment pass, Instant now) {
    try {
      semesterPolicy.validateRegistration(pass.getSemester(), now);
      return true;
    } catch (EnrollmentPolicyViolationException e) {
      return false;
    }
  }

  public SemesterEnrollmentResponse response(SemesterEnrollment pass) {
    var history = registrations.findBySemesterEnrollmentIdOrderByCreatedAtDesc(pass.getId());
    int count =
        (int)
            history.stream().filter(r -> r.getStatus() == ProgramRegistrationStatus.ACTIVE).count();
    BigDecimal selectedCredits = usedCredits(history);
    return new SemesterEnrollmentResponse(
        pass.getId(),
        SemesterResponse.from(pass.getSemester()),
        pass.getStatus(),
        pass.isActive(),
        pass.getCreditLimit(),
        count,
        selectedCredits,
        pass.getCreditLimit().subtract(selectedCredits).max(BigDecimal.ZERO),
        pass.isActive() && registrationOpen(pass, Instant.now()),
        pass.getEnrolledAt(),
        pass.getSourceOrderItem().getOrder().getPreferredProgramId(),
        history.stream()
            .map(r -> {
              var course = r.getEnrollment().getCourse();
              return new SemesterEnrollmentResponse.Registration(
                  r.getId(),
                  r.getCourseTemplateId(),
                  r.getCourseId(),
                  localized.text(course.getTitle(), course.getTitleEn()),
                  course.getSlug(),
                  r.getCredits(),
                  r.getStatus().name(),
                  r.getCreatedAt(),
                  r.getAccessExpiresAt(),
                  r.getWithdrawnAt(),
                  r.getRegisteredBy(),
                  r.getWithdrawnBy(),
                  r.getWithdrawalReason());
            })
            .toList());
  }

  private BigDecimal usedCredits(List<SemesterCourseRegistration> selections) {
    return selections.stream()
        .filter(r -> r.getStatus() == ProgramRegistrationStatus.ACTIVE)
        .map(SemesterCourseRegistration::getCredits)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  private void requireReason(String reason) {
    if (reason == null || reason.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Give a reason for the administrator change");
    }
  }

  private ResponseStatusException notFound(String message) {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
  }

  private ResponseStatusException conflict(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }
}
