package com.gii.common.service.payment;

import com.gii.common.entity.course.Course;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.order.OrderItemRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CourseEnrollmentPolicyService {

  private static final Duration PENDING_ORDER_LIFETIME = Duration.ofMinutes(30);

  private final EnrollmentRepository enrollmentRepository;
  private final OrderItemRepository orderItemRepository;

  private final CoursePrerequisiteEligibilityService prerequisites;
  private final CourseTimetableService timetable;

  public void validateCheckout(Course course, UUID userId, Instant now) {
    validateCheckout(course, userId, now, null);
  }

  public void validateCheckout(Course course, UUID userId, Instant now, UUID orderId) {
    validateAdmission(course, userId, now, orderId, false, false, false, java.util.Set.of());
  }

  public void validateCandidate(
      Course course, UUID userId, Instant now, java.util.Set<UUID> ignored) {
    validateAdmission(course, userId, now, null, false, false, false, ignored);
  }

  /** Admin exceptions never bypass prerequisite requirements. */
  public void validateManualAdmission(
      Course course,
      UUID userId,
      Instant now,
      boolean overrideDates,
      boolean overrideCapacity,
      boolean allowUnpublished) {
    validateManualAdmission(
        course, userId, now, overrideDates, overrideCapacity, allowUnpublished, java.util.Set.of());
  }

  public void validateManualAdmission(
      Course course,
      UUID userId,
      Instant now,
      boolean overrideDates,
      boolean overrideCapacity,
      boolean allowUnpublished,
      java.util.Set<UUID> ignored) {
    validateAdmission(
        course, userId, now, null, overrideDates, overrideCapacity, allowUnpublished, ignored);
  }

  private void validateAdmission(
      Course course,
      UUID userId,
      Instant now,
      UUID orderId,
      boolean overrideDates,
      boolean overrideCapacity,
      boolean allowUnpublished,
      java.util.Set<UUID> ignored) {
    prerequisites.validate(userId, course, orderId);
    if (!allowUnpublished && course.getStatus() != PublishStatus.PUBLISHED) {
      throw new EnrollmentPolicyViolationException("Course is not available");
    }
    timetable.validateStudent(course, userId, now, ignored);
    if (!overrideDates) {
      validateWindow(course, now);
    }
    if (overrideCapacity || course.getCapacity() == null) {
      return;
    }
    long occupied =
        enrollmentRepository.countAvailableSeatsInUse(course.getId(), EnrollmentStatus.ACTIVE, now);
    long reserved =
        orderItemRepository.countPendingReservations(
            course.getId(), userId, now.minus(PENDING_ORDER_LIFETIME));
    if (occupied + reserved >= course.getCapacity()) {
      throw new EnrollmentPolicyViolationException("Course capacity has been reached");
    }
  }

  public void validateActivation(
      Course course, UUID userId, UUID orderId, Instant purchasedAt, Instant now) {
    prerequisites.validate(userId, course, orderId);
    validatePublishedAndWindow(course, purchasedAt);
    timetable.validateStudent(course, userId, now);
    if (course.getCapacity() == null) {
      return;
    }
    long occupied =
        enrollmentRepository.countAvailableSeatsInUse(course.getId(), EnrollmentStatus.ACTIVE, now);
    if (occupied >= course.getCapacity()) {
      throw new EnrollmentPolicyViolationException("Course capacity has been reached");
    }
  }

  /**
   * Non-throwing display check: whether a student could enroll in this course right now (published,
   * inside its registration/enrollment window, and under capacity). Ignores per-user state (pending
   * reservations, prerequisites) since it's for showing availability, not validating a specific
   * checkout.
   */
  public boolean isEnrollable(Course course, Instant now) {
    if (course.getStatus() != PublishStatus.PUBLISHED) {
      return false;
    }
    if (!timetable.ready(course, now)) {
      return false;
    }
    if (course.getSemester() != null) {
      if (now.isBefore(course.getSemester().getRegistrationStartsAt())) {
        return false;
      }
      if (!now.isBefore(course.getSemester().getRegistrationEndsAt())) {
        return false;
      }
    }
    if (course.getEnrollmentStartsAt() != null && now.isBefore(course.getEnrollmentStartsAt())) {
      return false;
    }
    if (course.getEnrollmentEndsAt() != null && !now.isBefore(course.getEnrollmentEndsAt())) {
      return false;
    }
    if (course.getCapacity() == null) {
      return true;
    }
    long occupied =
        enrollmentRepository.countAvailableSeatsInUse(course.getId(), EnrollmentStatus.ACTIVE, now);
    return occupied < course.getCapacity();
  }

  public Instant calculateExpiry(Course course, Instant enrolledAt) {
    return course.getAccessDurationDays() == null
        ? null
        : enrolledAt.plus(Duration.ofDays(course.getAccessDurationDays()));
  }

  private void validatePublishedAndWindow(Course course, Instant at) {
    if (course.getStatus() != PublishStatus.PUBLISHED) {
      throw new EnrollmentPolicyViolationException("Course is not available");
    }
    validateWindow(course, at);
  }

  private void validateWindow(Course course, Instant at) {
    if (course.getSemester() != null) {
      if (at.isBefore(course.getSemester().getRegistrationStartsAt())) {
        throw new EnrollmentPolicyViolationException("Semester registration has not opened");
      }
      if (!at.isBefore(course.getSemester().getRegistrationEndsAt())) {
        throw new EnrollmentPolicyViolationException("Semester registration has closed");
      }
    }
    if (course.getEnrollmentStartsAt() != null && at.isBefore(course.getEnrollmentStartsAt())) {
      throw new EnrollmentPolicyViolationException("Course enrollment has not opened");
    }
    if (course.getEnrollmentEndsAt() != null && !at.isBefore(course.getEnrollmentEndsAt())) {
      throw new EnrollmentPolicyViolationException("Course enrollment has closed");
    }
  }
}
