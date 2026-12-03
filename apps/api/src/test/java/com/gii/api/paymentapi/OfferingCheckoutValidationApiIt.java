package com.gii.api.paymentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.api.service.payment.bkash.BkashCheckoutService;
import com.gii.api.service.payment.sslcommerz.SslcommerzCheckoutService;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.user.User;
import com.gii.common.enums.OrderProvider;
import com.gii.common.enums.OrderStatus;
import com.gii.common.enums.PublishStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

class OfferingCheckoutValidationApiIt extends AbstractPaymentApiIntegrationTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private BkashCheckoutService bkash;
  @MockitoBean private SslcommerzCheckoutService sslcommerz;

  @AfterEach
  void cleanup() {
    cleanupPaymentData();
  }

  @Test
  void duplicateCourseDefinitionsAreRejectedBeforeCreatingAnOrder() throws Exception {
    var buyer = user("Buyer", "offering-buyer@example.com");
    var pair = siblings(buyer);
    rejectCheckout(buyer, courseLine(pair.getFirst()) + "," + courseLine(pair.getLast()));
  }

  @Test
  void collectionCannotBypassTheOneOfferingRule() throws Exception {
    var buyer = user("Buyer", "offering-pack@example.com");
    var pair = siblings(buyer);
    var pack = collection("Pack", "offering-pack", buyer, PublishStatus.PUBLISHED, BigDecimal.TEN);
    collectionCourse(pack, pair.getFirst(), 1, true);
    collectionCourse(pack, pair.getLast(), 2, true);
    rejectCheckout(buyer, collectionLine(pack.getId()));
  }

  @Test
  void standaloneCourseAndCollectionCannotPurchaseSiblingOfferings() throws Exception {
    var buyer = user("Buyer", "offering-mixed@example.com");
    var pair = siblings(buyer);
    var pack = collection("Pack", "offering-mixed", buyer, PublishStatus.PUBLISHED, BigDecimal.TEN);
    collectionCourse(pack, pair.getFirst(), 1, true);
    rejectCheckout(buyer, collectionLine(pack.getId()) + "," + courseLine(pair.getLast()));
  }

  @Test
  void distinctCoursesCanStillBePurchasedTogether() throws Exception {
    var buyer = user("Buyer", "offering-valid@example.com");
    var first = course("Arabic", "valid-arabic", buyer, PublishStatus.PUBLISHED, BigDecimal.TEN);
    var second = course("Tajweed", "valid-tajweed", buyer, PublishStatus.PUBLISHED, BigDecimal.TEN);
    mvc.perform(
            post("/checkout/orders")
                .with(authentication(studentAuth(buyer.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"items\":[" + courseLine(first) + "," + courseLine(second) + "]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalAmount").value(20));
    assertThat(orderRepository.count()).isEqualTo(1);
    verifyNoInteractions(bkash, sslcommerz);
  }

  @Test
  void existingInvalidPendingOrderCannotInitiateEitherPaymentProvider() throws Exception {
    var buyer = user("Buyer", "offering-legacy@example.com");
    var pair = siblings(buyer);
    var pending = order(buyer, OrderStatus.PENDING, OrderProvider.SSLCOMMERZ, null, BigDecimal.TEN);
    orderItem(pending, pair.getFirst(), BigDecimal.TEN, BigDecimal.ZERO);
    orderItem(pending, pair.getLast(), BigDecimal.TEN, BigDecimal.ZERO);
    for (var provider : List.of(OrderProvider.BKASH, OrderProvider.SSLCOMMERZ)) {
      mvc.perform(
              post("/payments/{id}/initiate", pending.getId())
                  .with(authentication(studentAuth(buyer.getId())))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"provider\":\"" + provider + "\"}"))
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.detail").value("Choose only one offering of the same course"));
    }
    assertThat(paymentAttemptRepository.count()).isZero();
    assertThat(orderRepository.findById(pending.getId()).orElseThrow().getProviderTxnId()).isNull();
    verifyNoInteractions(bkash, sslcommerz);
  }

  @Test
  void unpublishedOrClosedOfferingCannotInitiatePaymentForAnExistingOrder() throws Exception {
    var buyer = user("Buyer", "offering-closed@example.com");
    var course = course("Arabic", "closed-arabic", buyer, PublishStatus.PUBLISHED, BigDecimal.TEN);
    var pending = order(buyer, OrderStatus.PENDING, OrderProvider.SSLCOMMERZ, null, BigDecimal.TEN);
    orderItem(pending, course, BigDecimal.TEN, BigDecimal.ZERO);
    for (boolean unpublished : List.of(true, false)) {
      course.setStatus(unpublished ? PublishStatus.DRAFT : PublishStatus.PUBLISHED);
      course.setEnrollmentEndsAt(unpublished ? null : Instant.now().minusSeconds(60));
      courseRepository.saveAndFlush(course);
      mvc.perform(
              post("/payments/{id}/initiate", pending.getId())
                  .with(authentication(studentAuth(buyer.getId())))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"provider\":\"BKASH\"}"))
          .andExpect(status().isConflict());
    }
    assertThat(paymentAttemptRepository.count()).isZero();
    verifyNoInteractions(bkash, sslcommerz);
  }

  private List<Course> siblings(User creator) {
    var first =
        course("Morning", "arabic-morning", creator, PublishStatus.PUBLISHED, BigDecimal.TEN);
    var second =
        course("Evening", "arabic-evening", creator, PublishStatus.PUBLISHED, BigDecimal.TEN);
    second.setTemplate(first.getTemplate());
    return List.of(first, courseRepository.saveAndFlush(second));
  }

  private void rejectCheckout(User buyer, String items) throws Exception {
    mvc.perform(
            post("/checkout/orders")
                .with(authentication(studentAuth(buyer.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"items\":[" + items + "]}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value("Choose only one offering of the same course"));
    assertThat(orderRepository.count()).isZero();
    assertThat(paymentAttemptRepository.count()).isZero();
    verifyNoInteractions(bkash, sslcommerz);
  }

  private String courseLine(Course course) {
    return "{\"itemType\":\"COURSE\",\"courseId\":\"" + course.getId() + "\"}";
  }

  private String collectionLine(UUID id) {
    return "{\"itemType\":\"COLLECTION\",\"collectionId\":\"" + id + "\"}";
  }
}
