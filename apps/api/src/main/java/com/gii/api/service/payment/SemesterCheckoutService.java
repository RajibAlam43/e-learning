package com.gii.api.service.payment;

import com.gii.api.model.response.payment.CheckoutOrderItemResponse;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.common.entity.order.Order;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.enums.OrderItemType;
import com.gii.common.enums.OrderProvider;
import com.gii.common.enums.OrderStatus;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.academic.SemesterRepository;
import com.gii.common.repository.order.OrderItemRepository;
import com.gii.common.repository.order.OrderRepository;
import com.gii.common.service.payment.EnrollmentMutationLockService;
import com.gii.common.service.payment.EnrollmentPolicyViolationException;
import com.gii.common.service.payment.PaidOrderEnrollmentService;
import com.gii.common.service.payment.SemesterEnrollmentPolicyService;
import java.math.BigDecimal;
import java.time.Instant;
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
@Transactional
public class SemesterCheckoutService {
  private final CurrentUserService users;
  private final SemesterRepository semesters;
  private final SemesterEnrollmentRepository enrollments;
  private final OrderRepository orders;
  private final OrderItemRepository items;
  private final EnrollmentMutationLockService mutationLock;
  private final SemesterEnrollmentPolicyService policy;
  private final PaidOrderEnrollmentService paidOrders;
  private final PendingOrderEligibilityService eligibility;
  private final com.gii.common.service.payment.SemesterSelectionEnrollmentService selections;
  private final com.gii.common.service.payment.CoursePrerequisiteEligibilityService prerequisites;

  public CheckoutOrderResponse create(UUID semesterId, Authentication authentication) {
    return create(semesterId, authentication, null);
  }

  public CheckoutOrderResponse create(
      UUID semesterId, Authentication authentication, List<UUID> courseIds) {
    try {
      return createSelection(semesterId, authentication, courseIds);
    } catch (EnrollmentPolicyViolationException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
  }

  private CheckoutOrderResponse createSelection(
      UUID semesterId, Authentication authentication, List<UUID> courseIds) {
    var user = users.getCurrentUser(authentication);
    mutationLock.lock(user.getId());
    var semester =
        semesters
            .findByIdForUpdate(semesterId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Semester not found"));
    try {
      policy.validatePurchase(semester, Instant.now());
    } catch (EnrollmentPolicyViolationException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
    if (enrollments
        .findByUserIdAndSemesterId(user.getId(), semesterId)
        .filter(e -> e.isActive())
        .isPresent()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "You are already enrolled in this semester");
    }
    var selectedCourses =
        selections.validatePurchase(user.getId(), semester, semester.getCreditLimit(), courseIds);
    var requestedIds = courseIds == null ? List.<UUID>of() : courseIds.stream().sorted().toList();
    for (var pending : orders.findByUserIdAndStatus(user.getId(), OrderStatus.PENDING)) {
      if (pending.getCreatedAt().plusSeconds(1800).isBefore(Instant.now())) {
        continue;
      }
      var lines = items.findByOrderId(pending.getId());
      if (lines.size() == 1
          && lines.getFirst().getItemType() == OrderItemType.SEMESTER
          && lines.getFirst().getSemester().getId().equals(semesterId)
          && (lines.getFirst().getSemesterCourseIds() == null
                  ? List.<UUID>of()
                  : lines.getFirst().getSemesterCourseIds().stream().sorted().toList())
              .equals(requestedIds)) {
        if (pending.getAmountBdt().compareTo(semester.getEnrollmentPriceBdt()) != 0
            || lines.getFirst().getSemesterCreditLimit().compareTo(semester.getCreditLimit())
                != 0) {
          pending.setStatus(OrderStatus.CANCELLED);
          orders.saveAndFlush(pending);
          continue;
        }
        eligibility.validate(pending);
        return response(pending, lines.getFirst());
      }
    }
    Instant now = Instant.now();
    var order =
        orders.saveAndFlush(
            Order.builder()
                .user(user)
                .amountBdt(semester.getEnrollmentPriceBdt())
                .currency("BDT")
                .provider(OrderProvider.SSLCOMMERZ)
                .status(
                    semester.getEnrollmentPriceBdt().signum() == 0
                        ? OrderStatus.PAID
                        : OrderStatus.PENDING)
                .paidAt(semester.getEnrollmentPriceBdt().signum() == 0 ? now : null)
                .build());
    var item =
        items.saveAndFlush(
            OrderItem.builder()
                .order(order)
                .itemType(OrderItemType.SEMESTER)
                .semester(semester)
                .semesterCreditLimit(semester.getCreditLimit())
                .semesterCourseIds(requestedIds)
                .titleSnapshot(semester.getName())
                .priceBdt(semester.getEnrollmentPriceBdt())
                .discountBdt(BigDecimal.ZERO)
                .build());
    prerequisites.recordForOrder(order, selectedCourses);
    if (order.getStatus() == OrderStatus.PAID) {
      paidOrders.grant(order.getId());
    }
    return response(order, item);
  }

  private CheckoutOrderResponse response(Order order, OrderItem item) {
    var line =
        CheckoutOrderItemResponse.builder()
            .itemType(OrderItemType.SEMESTER)
            .semesterId(item.getSemester().getId())
            .courseName(item.getTitleSnapshot())
            .originalPrice(item.getPriceBdt())
            .discountAmount(BigDecimal.ZERO)
            .finalPrice(item.getPriceBdt())
            .build();
    return CheckoutOrderResponse.builder()
        .orderId(order.getId())
        .status(order.getStatus())
        .subtotal(order.getAmountBdt())
        .totalDiscount(BigDecimal.ZERO)
        .totalAmount(order.getAmountBdt())
        .currency(order.getCurrency())
        .customerEmail(order.getUser().getEmail())
        .customerPhone(order.getUser().getPhone())
        .expiresAt(order.getCreatedAt().plusSeconds(1800))
        .isExpired(false)
        .nextAction(order.getStatus() == OrderStatus.PAID ? "SELECT_COURSES" : "INITIATE_PAYMENT")
        .items(List.of(line))
        .build();
  }
}
