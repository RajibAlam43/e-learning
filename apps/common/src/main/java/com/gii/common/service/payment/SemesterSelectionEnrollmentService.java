package com.gii.common.service.payment;

import com.gii.common.entity.academic.Semester;
import com.gii.common.entity.academic.SemesterCourseRegistration;
import com.gii.common.entity.academic.SemesterEnrollment;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.ProgramRegistrationStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.SemesterCourseRegistrationRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SemesterSelectionEnrollmentService {
  private final CourseRepository courses;
  private final EnrollmentRepository enrollments;
  private final SemesterCourseRegistrationRepository registrations;
  private final EnrollmentMutationLockService mutationLock;
  private final CourseEnrollmentPolicyService policy;
  private final CourseTimetableService timetable;
  private final SemesterEnrollmentPolicyService semesterPolicy;
  private final ProgramCourseAccessService access;
  private final com.gii.common.repository.order.OrderItemRepository orderItems;

  public BigDecimal reserved(UUID userId, UUID passId, UUID excludedOrderId) {
    return orderItems.findPendingCoverage(userId, Instant.now().minusSeconds(1800)).stream()
        .filter(i ->
            !i.getOrder().getId().equals(excludedOrderId)
                && i.getCoverageSemesterEnrollment() != null
                && i.getCoverageSemesterEnrollment().getId().equals(passId))
        .map(i -> i.getCoverageCredits())
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  public void applyPurchased(SemesterEnrollment pass, List<UUID> ids) {
    var scope =
        courses.findAllById(ids).stream()
            .map(c -> c.getTemplate().getId())
            .collect(Collectors.toSet());
    apply(pass, scope, ids, true);
  }

  public List<Course> validatePurchase(
      UUID userId, Semester semester, BigDecimal limit, List<UUID> ids) {
    return validatePurchase(userId, semester, limit, ids, null);
  }

  public List<Course> validatePurchase(
      UUID userId, Semester semester, BigDecimal limit, List<UUID> ids, UUID orderId) {
    mutationLock.lock(userId);
    if (ids == null || ids.isEmpty()) {
      return List.of();
    }
    var selected = lockCourses(ids);
    validateIdentity(semester, selected, limit);
    for (var course : selected) {
      rejectOtherAccess(userId, course, Set.of(), Instant.now());
      policy.validateCheckout(course, userId, Instant.now(), orderId);
    }
    timetable.validateSelection(selected, Instant.now());
    return selected;
  }

  public void applyCovered(
      SemesterEnrollment pass, List<UUID> ids, com.gii.common.entity.order.Order order) {
    var scope =
        courses.findAllById(ids).stream()
            .map(c -> c.getTemplate().getId())
            .collect(Collectors.toSet());
    apply(pass, scope, ids, true, order);
  }

  public void apply(
      SemesterEnrollment pass, Set<UUID> scope, List<UUID> ids, boolean paidActivation) {
    apply(pass, scope, ids, paidActivation, pass.getSourceOrderItem().getOrder());
  }

  private void apply(
      SemesterEnrollment pass,
      Set<UUID> scope,
      List<UUID> ids,
      boolean paidActivation,
      com.gii.common.entity.order.Order order) {
    UUID userId = pass.getUser().getId();
    mutationLock.lock(userId);
    if (!pass.isActive()) {
      throw violation("Semester enrollment is inactive");
    }
    Instant now = Instant.now();
    if (!paidActivation) {
      semesterPolicy.validateRegistration(pass.getSemester(), now);
    }
    var previous =
        registrations.findBySemesterEnrollmentIdAndStatus(
            pass.getId(), ProgramRegistrationStatus.ACTIVE);
    var replacing = previous.stream().filter(r -> scope.contains(r.getCourseTemplateId())).toList();
    var ignored =
        replacing.stream().map(SemesterCourseRegistration::getCourseId).collect(Collectors.toSet());
    var chosen = lockCourses(ids);
    final BigDecimal used =
        previous.stream()
            .filter(r -> !scope.contains(r.getCourseTemplateId()))
            .map(SemesterCourseRegistration::getCredits)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    var reservedCredits =
        replacing.stream()
            .collect(
                Collectors.toMap(
                    SemesterCourseRegistration::getCourseTemplateId,
                    SemesterCourseRegistration::getCredits));
    validateIdentity(
        pass.getSemester(),
        chosen,
        pass.getCreditLimit()
            .subtract(used)
            .subtract(reserved(userId, pass.getId(), paidActivation ? order.getId() : null)),
        reservedCredits);
    for (var course : chosen) {
      if (!scope.contains(course.getTemplate().getId())) {
        throw violation("Course is outside the selected curriculum");
      }
      boolean same = replacing.stream().anyMatch(r -> r.getCourseId().equals(course.getId()));
      if (!same) {
        rejectOtherAccess(userId, course, ignored, now);
        if (paidActivation) {
          policy.validateActivation(course, userId, order.getId(), order.getCreatedAt(), now);
        } else {
          policy.validateCandidate(course, userId, now, ignored);
        }
      }
      timetable.validateStudent(course, userId, now, ignored);
    }
    timetable.validateSelection(chosen, now);
    var selectedIds = new HashSet<>(ids);
    for (var old : replacing) {
      if (selectedIds.contains(old.getCourseId())) {
        continue;
      }
      if (old.getEnrollment().getCompletedAt() != null) {
        throw violation("A completed course cannot be withdrawn");
      }
      old.setStatus(ProgramRegistrationStatus.WITHDRAWN);
      old.setWithdrawnAt(now);
      old.setWithdrawnBy(userId);
      old.setWithdrawalReason("Student changed course selection");
      registrations.saveAndFlush(old);
      access.refresh(old.getEnrollment(), now);
    }
    for (var course : chosen) {
      if (replacing.stream().anyMatch(r -> r.getCourseId().equals(course.getId()))) {
        continue;
      }
      var enrollment =
          enrollments.findByUserIdAndCourseIdForUpdate(userId, course.getId()).orElse(null);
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
              .courseId(course.getId())
              .credits(
                  reservedCredits.getOrDefault(course.getTemplate().getId(), course.getCredits()))
              .enrollment(enrollment)
              .status(ProgramRegistrationStatus.ACTIVE)
              .registeredBy(userId)
              .accessExpiresAt(policy.calculateExpiry(course, now))
              .build());
      access.refresh(enrollment, now);
    }
  }

  private List<Course> lockCourses(List<UUID> ids) {
    if (ids == null || ids.size() > 40 || new HashSet<>(ids).size() != ids.size()) {
      throw violation("Choose each course only once");
    }
    return ids.stream()
        .sorted()
        .map(id -> courses.findByIdForUpdate(id).orElseThrow(() -> violation("Course not found")))
        .toList();
  }

  private void validateIdentity(Semester semester, List<Course> chosen, BigDecimal limit) {
    validateIdentity(semester, chosen, limit, java.util.Map.of());
  }

  private void validateIdentity(
      Semester semester,
      List<Course> chosen,
      BigDecimal limit,
      java.util.Map<UUID, BigDecimal> reservedCredits) {
    var templates = new HashSet<UUID>();
    BigDecimal total = BigDecimal.ZERO;
    for (var course : chosen) {
      if (!templates.add(course.getTemplate().getId())) {
        throw violation("Choose only one offering of the same course");
      }
      if (course.getStudyMode() != StudyMode.SELF_PACED
          && (course.getSemester() == null
              || !course.getSemester().getId().equals(semester.getId()))) {
        throw violation("Choose a batch in the active academic semester or a self-paced course");
      }
      total =
          total.add(
              reservedCredits.getOrDefault(course.getTemplate().getId(), course.getCredits()));
    }
    if (total.compareTo(limit) > 0) {
      throw violation("This selection exceeds your semester credit allowance");
    }
  }

  private void rejectOtherAccess(UUID userId, Course course, Set<UUID> ignored, Instant now) {
    if (enrollments
        .findByUserIdAndTemplateIdAndStatus(
            userId, course.getTemplate().getId(), EnrollmentStatus.ACTIVE)
        .stream()
        .anyMatch(e ->
            !ignored.contains(e.getCourse().getId())
                && (e.getExpiresAt() == null || now.isBefore(e.getExpiresAt())))) {
      throw violation("You already have active access to this course");
    }
  }

  private EnrollmentPolicyViolationException violation(String message) {
    return new EnrollmentPolicyViolationException(message);
  }
}
