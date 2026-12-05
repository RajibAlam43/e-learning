package com.gii.api.paymentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gii.api.model.request.payment.CheckoutRequest;
import com.gii.api.model.request.payment.CreateCheckoutOrderItemRequest;
import com.gii.api.model.request.payment.InitiatePaymentRequest;
import com.gii.api.service.payment.CheckoutQuoteService;
import com.gii.api.service.payment.InitiatePaymentService;
import com.gii.api.service.payment.PendingOrderEligibilityService;
import com.gii.api.service.payment.UnifiedCheckoutService;
import com.gii.common.entity.course.Course;
import com.gii.common.enums.OrderItemType;
import com.gii.common.enums.OrderProvider;
import com.gii.common.enums.OrderStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PendingCheckoutPriceApiIt extends AbstractPaymentApiIntegrationTest {
  @Autowired private UnifiedCheckoutService checkout;
  @Autowired private CheckoutQuoteService quotes;
  @Autowired private InitiatePaymentService initiation;
  @Autowired private PendingOrderEligibilityService eligibility;

  @AfterEach
  void cleanup() {
    cleanupPaymentData();
  }

  @Test
  void acceptedUpdatedQuoteReplacesPendingOrderAndOldPriceCannotBePaid() {
    final var student = user("Price Student", "changed-price@example.test");
    student.setEmailVerifiedAt(Instant.now());
    userRepository.saveAndFlush(student);
    var course = pricedCourse(student, "changed-price", 600);
    var auth = studentAuth(student.getId());
    var original = checkout.create(purchase(List.of(course), 600), auth);
    assertThat(checkout.create(purchase(List.of(course), 600), auth).orderId())
        .isEqualTo(original.orderId());
    course.setPriceBdt(BigDecimal.valueOf(900));
    courseRepository.saveAndFlush(course);
    assertThatThrownBy(() ->
            initiation.execute(
                original.orderId(), new InitiatePaymentRequest(OrderProvider.SSLCOMMERZ), auth))
        .hasMessageContaining("Review checkout");
    assertThatThrownBy(() -> checkout.create(purchase(List.of(course), 600), auth))
        .hasMessageContaining("total has changed");
    assertThat(orderRepository.findById(original.orderId()).orElseThrow().getStatus())
        .isEqualTo(OrderStatus.PENDING);
    assertThat(quotes.quote(purchase(List.of(course), 900), auth).totalAmount())
        .isEqualByComparingTo("900");
    var replacement = checkout.create(purchase(List.of(course), 900), auth);
    assertThat(replacement.orderId()).isNotEqualTo(original.orderId());
    assertThat(replacement.totalAmount()).isEqualByComparingTo("900");
    assertThat(orderRepository.findById(original.orderId()).orElseThrow().getStatus())
        .isEqualTo(OrderStatus.CANCELLED);
    eligibility.validate(orderRepository.findById(replacement.orderId()).orElseThrow());
    assertThatThrownBy(() ->
            initiation.execute(
                original.orderId(), new InitiatePaymentRequest(OrderProvider.SSLCOMMERZ), auth))
        .hasMessageContaining("not payable");
    assertThat(paymentAttemptRepository.count()).isZero();
  }

  @Test
  void changedLinePricesReplacePendingOrderEvenWhenCartTotalStaysTheSame() {
    final var student = user("Offset Student", "offset-price@example.test");
    student.setEmailVerifiedAt(Instant.now());
    userRepository.saveAndFlush(student);
    var first = pricedCourse(student, "offset-price-a", 600);
    var second = pricedCourse(student, "offset-price-b", 900);
    var selected = List.of(first, second);
    var auth = studentAuth(student.getId());
    final var original = checkout.create(purchase(selected, 1500), auth);
    first.setPriceBdt(BigDecimal.valueOf(800));
    second.setPriceBdt(BigDecimal.valueOf(700));
    courseRepository.saveAllAndFlush(selected);
    var replacement = checkout.create(purchase(selected, 1500), auth);
    assertThat(replacement.orderId()).isNotEqualTo(original.orderId());
    assertThat(replacement.totalAmount()).isEqualByComparingTo("1500");
    assertThat(orderRepository.findById(original.orderId()).orElseThrow().getStatus())
        .isEqualTo(OrderStatus.CANCELLED);
    assertThat(orderItemRepository.findByOrderId(replacement.orderId()))
        .anySatisfy(item -> {
          assertThat(item.getCourse().getId()).isEqualTo(first.getId());
          assertThat(item.getPriceBdt()).isEqualByComparingTo("800");
        })
        .anySatisfy(item -> {
          assertThat(item.getCourse().getId()).isEqualTo(second.getId());
          assertThat(item.getPriceBdt()).isEqualByComparingTo("700");
        });
    eligibility.validate(orderRepository.findById(replacement.orderId()).orElseThrow());
  }

  private Course pricedCourse(com.gii.common.entity.user.User student, String slug, int price) {
    var course = course(slug, slug, student, PublishStatus.PUBLISHED, BigDecimal.valueOf(price));
    course.setStudyMode(StudyMode.SELF_PACED);
    return courseRepository.saveAndFlush(course);
  }

  private CheckoutRequest purchase(List<Course> selected, int total) {
    return new CheckoutRequest(
        selected.stream()
            .map(course ->
                new CreateCheckoutOrderItemRequest(OrderItemType.COURSE, course.getId(), null))
            .toList(),
        null,
        null,
        BigDecimal.valueOf(total),
        true);
  }
}
