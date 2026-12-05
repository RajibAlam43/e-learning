package com.gii.api.service.payment;

import com.gii.api.model.request.payment.CreateCheckoutOrderRequest;
import com.gii.api.model.response.payment.CheckoutOrderItemResponse;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.order.Order;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.enums.OrderItemType;
import com.gii.common.enums.OrderStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.collection.CollectionEnrollmentRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.order.OrderItemRepository;
import com.gii.common.repository.order.OrderRepository;
import com.gii.common.service.payment.CourseCoverageService;
import com.gii.common.service.payment.CourseEnrollmentPolicyService;
import com.gii.common.service.payment.CoursePrerequisiteEligibilityService;
import com.gii.common.service.payment.CourseTimetableService;
import com.gii.common.service.payment.PaidOrderEnrollmentService;
import java.math.BigDecimal;
import java.time.Instant;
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
public class AutoCoveredCourseOrderService {
  private final CurrentUserService users;
  private final CourseRepository courses;
  private final OrderRepository orders;
  private final OrderItemRepository items;
  private final CollectionEnrollmentRepository programs;
  private final SemesterEnrollmentRepository passes;
  private final CourseCoverageService coverage;
  private final CourseEnrollmentPolicyService policy;
  private final CourseTimetableService timetable;
  private final CoursePrerequisiteEligibilityService prerequisites;
  private final CourseCheckoutAccessService access;
  private final PaidOrderEnrollmentService paid;
  private final LocalizedContentService localized;

  public Map<UUID, CourseCoverageService.Coverage> plan(UUID userId, List<Course> selected) {
    var pending = matchingPending(userId, selected);
    return coverage.plan(userId, selected, pending == null ? null : pending.getId());
  }

  public CheckoutOrderResponse attempt(CreateCheckoutOrderRequest request, Authentication auth) {
    if (request.items().stream().anyMatch(i -> i.itemType() != OrderItemType.COURSE)) {
      return null;
    }
    var user = users.getCurrentUser(auth);
    var selected =
        request.items().stream()
            .map(i -> courses.findById(i.courseId()).orElseThrow(() -> bad("Course not found")))
            .toList();
    var plan = plan(user.getId(), selected);
    var previous = matchingPending(user.getId(), selected);
    boolean previouslyCovered =
        previous != null
            && items.findByOrderId(previous.getId()).stream()
                .anyMatch(i ->
                    i.getCoverageProgramEnrollment() != null
                        || i.getCoverageSemesterEnrollment() != null);
    if (plan.values().stream().noneMatch(c -> c.covered()) && !previouslyCovered) {
      return null;
    }
    if (new HashSet<>(selected.stream().map(c -> c.getTemplate().getId()).toList()).size()
        != selected.size()) {
      throw bad("Choose each course only once");
    }
    selected.stream()
        .map(Course::getId)
        .sorted()
        .forEach(id -> courses.findByIdForUpdate(id).orElseThrow());
    for (var course : selected) {
      if (course.getStatus() != PublishStatus.PUBLISHED) {
        throw bad("Course is unavailable");
      }
      String error = access.error(user.getId(), course);
      if (error != null) {
        throw bad(error);
      }
      policy.validateCheckout(course, user.getId(), Instant.now());
    }
    timetable.validateSelection(selected, Instant.now());
    if (previous != null) {
      boolean same =
          items.findByOrderId(previous.getId()).stream()
              .allMatch(i -> {
                var source = plan.get(i.getCourse().getId());
                var oldSource =
                    i.getCoverageProgramEnrollment() != null
                        ? i.getCoverageProgramEnrollment().getId()
                        : i.getCoverageSemesterEnrollment() != null
                            ? i.getCoverageSemesterEnrollment().getId()
                            : null;
                return java.util.Objects.equals(oldSource, source.enrollmentId())
                    && i.getPriceBdt().compareTo(CourseCoverageService.originalPrice(i.getCourse()))
                        == 0
                    && i.getDiscountBdt()
                            .compareTo(CourseCoverageService.discount(i.getCourse(), source))
                        == 0;
              });
      if (same) {
        return response(previous);
      }
      previous.setStatus(OrderStatus.CANCELLED);
      orders.saveAndFlush(previous);
    }
    var order =
        orders.saveAndFlush(
            Order.builder()
                .user(user)
                .amountBdt(BigDecimal.ZERO)
                .currency("BDT")
                .provider(com.gii.common.enums.OrderProvider.SSLCOMMERZ)
                .status(OrderStatus.PENDING)
                .build());
    BigDecimal total = BigDecimal.ZERO;
    int position = 0;
    for (var course : selected) {
      var source = plan.get(course.getId());
      var price = CourseCoverageService.originalPrice(course);
      var line =
          OrderItem.builder()
              .order(order)
              .itemType(OrderItemType.COURSE)
              .course(course)
              .titleSnapshot(course.getTitle())
              .titleSnapshotEn(course.getTitleEn())
              .priceBdt(price)
              .discountBdt(CourseCoverageService.discount(course, source))
              .checkoutPosition(position++)
              .build();
      if (source.type().equals("PROGRAM")) {
        line.setCoverageProgramEnrollment(programs.findById(source.enrollmentId()).orElseThrow());
      }
      if (source.type().equals("SEMESTER")) {
        line.setCoverageSemesterEnrollment(passes.findById(source.enrollmentId()).orElseThrow());
      }
      if (source.covered()) {
        line.setCoverageCredits(source.credits());
      }
      items.saveAndFlush(line);
      total = total.add(price.subtract(line.getDiscountBdt()));
    }
    prerequisites.recordForOrder(order, selected);
    order.setAmountBdt(total);
    if (total.signum() == 0) {
      order.setStatus(OrderStatus.PAID);
      order.setPaidAt(Instant.now());
    }
    orders.saveAndFlush(order);
    if (total.signum() == 0) {
      paid.grant(order.getId());
    }
    return response(order);
  }

  private Order matchingPending(UUID userId, List<Course> selected) {
    var ids = selected.stream().map(Course::getId).collect(java.util.stream.Collectors.toSet());
    return orders.findByUserIdAndStatus(userId, OrderStatus.PENDING).stream()
        .filter(o -> o.getCreatedAt().isAfter(Instant.now().minusSeconds(1800)))
        .filter(o -> {
          var lines = items.findByOrderId(o.getId());
          return lines.size() == selected.size()
              && lines.stream()
                  .allMatch(i ->
                      i.getItemType() == OrderItemType.COURSE
                          && ids.contains(i.getCourse().getId()));
        })
        .sorted(java.util.Comparator.comparing(Order::getCreatedAt).reversed())
        .findFirst()
        .orElse(null);
  }

  private CheckoutOrderResponse response(Order order) {
    var lines = items.findByOrderId(order.getId());
    var subtotal =
        lines.stream().map(OrderItem::getPriceBdt).reduce(BigDecimal.ZERO, BigDecimal::add);
    return CheckoutOrderResponse.builder()
        .orderId(order.getId())
        .status(order.getStatus())
        .currency(order.getCurrency())
        .subtotal(subtotal)
        .totalDiscount(subtotal.subtract(order.getAmountBdt()))
        .totalAmount(order.getAmountBdt())
        .customerEmail(order.getUser().getEmail())
        .customerPhone(order.getUser().getPhone())
        .expiresAt(order.getCreatedAt().plusSeconds(1800))
        .isExpired(false)
        .nextAction(order.getStatus() == OrderStatus.PAID ? "ENROLLED" : "INITIATE_PAYMENT")
        .items(
            lines.stream()
                .map(i ->
                    CheckoutOrderItemResponse.builder()
                        .itemType(i.getItemType())
                        .courseId(i.getCourse().getId())
                        .courseName(localized.text(i.getTitleSnapshot(), i.getTitleSnapshotEn()))
                        .courseSlug(i.getCourse().getSlug())
                        .originalPrice(i.getPriceBdt())
                        .discountAmount(i.getDiscountBdt())
                        .finalPrice(i.getPriceBdt().subtract(i.getDiscountBdt()))
                        .build())
                .toList())
        .build();
  }

  private ResponseStatusException bad(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }
}
