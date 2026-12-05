package com.gii.api.service.payment;

import com.gii.common.entity.course.Course;
import com.gii.common.entity.order.Order;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.enums.OrderItemType;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.order.OrderItemCourseRepository;
import com.gii.common.repository.order.OrderItemRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PendingOrderEligibilityService {

  private final OrderItemRepository orderItemRepository;
  private final OrderItemCourseRepository orderItemCourseRepository;
  private final CourseRepository courseRepository;
  private final OfferingEnrollmentPolicyService offeringEnrollmentPolicyService;
  private final CheckoutCourseSelectionService courseSelectionService;
  private final com.gii.common.service.payment.EnrollmentMutationLockService mutationLock;
  private final com.gii.common.service.payment.SemesterEnrollmentPolicyService semesterPolicy;
  private final com.gii.common.repository.academic.SemesterEnrollmentRepository semesterEnrollments;
  private final com.gii.common.service.payment.SemesterSelectionEnrollmentService
      semesterSelections;
  private final com.gii.common.service.payment.CourseCoverageService coverage;

  @Transactional
  public void validate(Order order) {
    mutationLock.lock(order.getUser().getId());
    List<Course> courses = new ArrayList<>();
    for (OrderItem item : orderItemRepository.findByOrderId(order.getId())) {
      if (item.getItemType() == OrderItemType.SEMESTER) {
        try {
          semesterPolicy.validatePurchase(item.getSemester(), Instant.now());
        } catch (com.gii.common.service.payment.EnrollmentPolicyViolationException e) {
          throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
        if (semesterEnrollments
            .findByUserIdAndSemesterId(order.getUser().getId(), item.getSemester().getId())
            .filter(e -> e.isActive())
            .isPresent()) {
          throw new ResponseStatusException(
              HttpStatus.CONFLICT, "You are already enrolled in this semester");
        }
        try {
          semesterSelections.validatePurchase(
              order.getUser().getId(),
              item.getSemester(),
              item.getSemesterCreditLimit(),
              item.getSemesterCourseIds(),
              order.getId());
        } catch (com.gii.common.service.payment.EnrollmentPolicyViolationException e) {
          throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
        continue;
      }
      if (item.getItemType() == OrderItemType.COURSE) {
        courses.add(item.getCourse());
        continue;
      }
      if (item.getCollection().getStatus() != PublishStatus.PUBLISHED) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Collection is not available");
      }
      if (item.getProgramSnapshot() != null && item.getProgramSnapshot().creditBased()) {
        continue;
      }
      List<Course> purchasedCourses =
          orderItemCourseRepository.findByOrderItemIdOrderByPositionAsc(item.getId()).stream()
              .map(snapshot -> snapshot.getCourse())
              .toList();
      if (purchasedCourses.isEmpty()) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "Collection purchase has no course snapshot");
      }
      courses.addAll(purchasedCourses);
    }

    Instant now = Instant.now();
    List<Course> lockedCourses =
        courses.stream()
            .map(Course::getId)
            .distinct()
            .sorted(Comparator.naturalOrder())
            .map(this::lockCourse)
            .toList();
    courseSelectionService.validate(lockedCourses);
    lockedCourses.forEach(course ->
        offeringEnrollmentPolicyService.validateCheckout(
            course, order.getUser().getId(), now, order.getId()));
    var lines =
        orderItemRepository.findByOrderId(order.getId()).stream()
            .sorted(
                java.util.Comparator.comparing(
                        OrderItem::getCheckoutPosition,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))
                    .thenComparing(OrderItem::getId))
            .toList();
    if (lines.stream().allMatch(i -> i.getItemType() == OrderItemType.COURSE)) {
      var funding =
          coverage.plan(
              order.getUser().getId(),
              lines.stream().map(OrderItem::getCourse).toList(),
              order.getId());
      for (var item : lines) {
        var source = funding.get(item.getCourse().getId());
        var previous =
            item.getCoverageProgramEnrollment() != null
                ? item.getCoverageProgramEnrollment().getId()
                : item.getCoverageSemesterEnrollment() != null
                    ? item.getCoverageSemesterEnrollment().getId()
                    : null;
        if (!java.util.Objects.equals(previous, source.enrollmentId())
            || item.getPriceBdt()
                    .compareTo(
                        com.gii.common.service.payment.CourseCoverageService.originalPrice(
                            item.getCourse()))
                != 0
            || item.getDiscountBdt()
                    .compareTo(
                        com.gii.common.service.payment.CourseCoverageService.discount(
                            item.getCourse(), source))
                != 0) {
          throw new ResponseStatusException(
              HttpStatus.CONFLICT, "Enrollment coverage changed. Review checkout before paying.");
        }
      }
    }
  }

  private Course lockCourse(UUID courseId) {
    return courseRepository
        .findByIdForUpdate(courseId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
  }
}
