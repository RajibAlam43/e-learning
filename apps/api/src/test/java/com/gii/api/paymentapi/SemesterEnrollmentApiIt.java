package com.gii.api.paymentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.api.service.academic.SemesterEnrollmentService;
import com.gii.api.service.payment.bkash.BkashCheckoutService;
import com.gii.api.service.payment.sslcommerz.SslcommerzCheckoutService;
import com.gii.common.entity.academic.Semester;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.user.User;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.OrderStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.SemesterCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.academic.SemesterRepository;
import com.gii.common.service.payment.PaidOrderEnrollmentService;
import com.gii.common.service.payment.ProgramCourseAccessService;
import com.gii.common.service.payment.RefundedOrderEnrollmentService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

class SemesterEnrollmentApiIt extends AbstractPaymentApiIntegrationTest {
  @Autowired private MockMvc mvc;
  @Autowired private SemesterRepository semesters;
  @Autowired private SemesterEnrollmentRepository passes;
  @Autowired private SemesterCourseRegistrationRepository selections;
  @Autowired private SemesterEnrollmentService registration;
  @Autowired private PaidOrderEnrollmentService paid;
  @Autowired private RefundedOrderEnrollmentService refunded;
  @Autowired private ProgramCourseAccessService access;
  @MockitoBean private BkashCheckoutService bkash;
  @MockitoBean private SslcommerzCheckoutService sslcommerz;
  private final ObjectMapper json = new ObjectMapper();

  @AfterEach
  void cleanup() {
    selections.deleteAll();
    passes.deleteAll();
    cleanupPaymentData();
    semesters.deleteAll();
  }

  @Test
  void semesterRoutesAndPaymentTypeAreDocumented() throws Exception {
    String document =
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/student/semesters/{semesterId}/orders'].post").exists())
            .andExpect(
                jsonPath("$.components.schemas.SemesterEnrollmentResponse.properties.creditLimit")
                    .exists())
            .andReturn()
            .getResponse()
            .getContentAsString();
    java.nio.file.Path file = java.nio.file.Path.of("build/openapi/semester-enrollment.json");
    java.nio.file.Files.createDirectories(file.getParent());
    java.nio.file.Files.writeString(file, document);
  }

  @Test
  void paidCheckoutIsReusableAndGrantsOnlyAfterPaymentConfirmation() throws Exception {
    final var buyer = user("Buyer", "semester-paid@example.com");
    final var semester = semester(BigDecimal.valueOf(1500), 18);
    UUID orderId = buy(buyer, semester);
    assertThat(buy(buyer, semester)).isEqualTo(orderId);
    assertThat(passes.count()).isZero();
    final var order = orderRepository.findById(orderId).orElseThrow();
    order.setStatus(OrderStatus.PAID);
    order.setPaidAt(Instant.now());
    orderRepository.saveAndFlush(order);
    paid.grant(orderId);
    paid.grant(orderId);
    assertThat(passes.count()).isEqualTo(1);
    assertThat(enrollmentRepository.count()).isZero();
    mvc.perform(
            get("/checkout/orders/{id}", orderId).with(authentication(studentAuth(buyer.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.coursesEnrolled").value(true))
        .andExpect(
            jsonPath("$.actionUrl")
                .value("/student/enrollment?tab=guided&semesterId=" + semester.getId()));
    mvc.perform(
            get("/student/orders/{id}/receipt", orderId)
                .with(authentication(studentAuth(buyer.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].itemName").value("Spring semester"));
    verifyNoInteractions(bkash, sslcommerz);
  }

  @Test
  void allowanceIncludesSelfPacedCoursesAndRejectsTheSeventhSelection() throws Exception {
    final var buyer = user("Buyer", "semester-limit@example.com");
    final var semester = semester(BigDecimal.ZERO, 18);
    buy(buyer, semester);
    for (int i = 0; i < 6; i++) {
      final var course = offering(buyer, semester, i == 5);
      select(buyer, semester, course, 200);
      select(buyer, semester, course, 200);
    }
    select(buyer, semester, offering(buyer, semester, false), 409);
    mvc.perform(get("/student/semesters").with(authentication(studentAuth(buyer.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].selectedCount").value(6))
        .andExpect(jsonPath("$[0].remainingCredits").value(0));
    assertThat(enrollmentRepository.count()).isEqualTo(6);
  }

  @Test
  void creditsAllowMoreThanSixCoursesAndEnforceFractionalBoundary() throws Exception {
    final var buyer = user("Buyer", "semester-credit-budget@example.com");
    final var semester = semester(BigDecimal.ZERO, 18);
    buy(buyer, semester);
    for (int i = 0; i < 7; i++) {
      final var course = offeringWithCredits(buyer, semester, "2");
      select(buyer, semester, course, 200);
    }
    select(buyer, semester, offeringWithCredits(buyer, semester, "3.5"), 200);
    final var tooLarge = offeringWithCredits(buyer, semester, "1");
    select(buyer, semester, tooLarge, 409);
    mvc.perform(
            get("/student/semesters/{id}/courses", semester.getId())
                .with(authentication(studentAuth(buyer.getId()))))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$[?(@.courseId == '" + tooLarge.getId() + "')].available").value(false));
    select(buyer, semester, offeringWithCredits(buyer, semester, "0.5"), 200);
    final var report = registration.list(buyer.getId()).getFirst();
    assertThat(report.selectedCount()).isEqualTo(9);
    assertThat(report.selectedCredits()).isEqualByComparingTo("18");
    assertThat(report.remainingCredits()).isZero();
  }

  @Test
  void selectedCreditCostDoesNotDriftWhenBlueprintCreditsChange() throws Exception {
    final var buyer = user("Buyer", "semester-credit-snapshot@example.com");
    final var semester = semester(BigDecimal.ZERO, 3);
    buy(buyer, semester);
    final var morning = offering(buyer, semester, false);
    select(buyer, semester, morning, 200);
    morning.getTemplate().setCredits(BigDecimal.valueOf(4));
    courseTemplateRepository.saveAndFlush(morning.getTemplate());
    final var evening = offering(buyer, semester, false);
    evening.setTemplate(morning.getTemplate());
    courseRepository.saveAndFlush(evening);
    select(buyer, semester, evening, 200);
    final var report = registration.list(buyer.getId()).getFirst();
    assertThat(report.selectedCredits()).isEqualByComparingTo("3");
    assertThat(report.remainingCredits()).isZero();
  }

  @Test
  void selectingSiblingKeepsItsCreditReservation() throws Exception {
    final var buyer = user("Buyer", "semester-switch@example.com");
    final var semester = semester(BigDecimal.ZERO, 3);
    buy(buyer, semester);
    final var morning = offering(buyer, semester, false);
    final var evening = offering(buyer, semester, false);
    evening.setTemplate(morning.getTemplate());
    courseRepository.saveAndFlush(evening);
    select(buyer, semester, morning, 200);
    select(buyer, semester, evening, 200);
    assertThat(
            enrollmentRepository
                .findByUserIdAndCourseId(buyer.getId(), morning.getId())
                .orElseThrow()
                .getStatus())
        .isEqualTo(EnrollmentStatus.REVOKED);
    assertThat(
            enrollmentRepository
                .findByUserIdAndCourseId(buyer.getId(), evening.getId())
                .orElseThrow()
                .getStatus())
        .isEqualTo(EnrollmentStatus.ACTIVE);
    final var report = registration.list(buyer.getId()).getFirst();
    assertThat(report.selectedCount()).isEqualTo(1);
    final var selection =
        report.registrations().stream()
            .filter(r -> r.status().equals("ACTIVE"))
            .findFirst()
            .orElseThrow();
    mvc.perform(
            delete(
                    "/student/semesters/{id}/registrations/{registration}",
                    semester.getId(),
                    selection.registrationId())
                .with(authentication(studentAuth(buyer.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.remainingCredits").value(3));
  }

  @Test
  void unavailableCoursesAndOtherSemesterCohortsAreRejected() throws Exception {
    final var buyer = user("Buyer", "semester-availability@example.com");
    final var semester = semester(BigDecimal.ZERO, 18);
    buy(buyer, semester);
    select(buyer, semester, offering(buyer, semester(BigDecimal.ZERO, 18), false), 409);
    final var draft = offering(buyer, semester, false);
    draft.setStatus(PublishStatus.DRAFT);
    courseRepository.saveAndFlush(draft);
    select(buyer, semester, draft, 409);
    final var full = offering(buyer, semester, false);
    full.setCapacity(1);
    courseRepository.saveAndFlush(full);
    enrollment(
        user("Existing student", "semester-full@example.com"), full, EnrollmentStatus.ACTIVE);
    select(buyer, semester, full, 409);
    assertThat(enrollmentRepository.findByUserIdAndCourseId(buyer.getId(), full.getId())).isEmpty();
    final var stranger = user("Other", "semester-stranger@example.com");
    mvc.perform(
            get("/student/semesters/{id}/courses", semester.getId())
                .with(authentication(studentAuth(stranger.getId()))))
        .andExpect(status().isNotFound());
  }

  @Test
  void closedRegistrationRequiresAnAuditedAdminChange() throws Exception {
    final var buyer = user("Buyer", "semester-cutoff@example.com");
    final var admin = user("Admin", "semester-reviewer@example.com");
    final var semester = semester(BigDecimal.ZERO, 18);
    buy(buyer, semester);
    final var course = offering(buyer, semester, false);
    semester.setRegistrationEndsAt(Instant.now().minusSeconds(10));
    semesters.saveAndFlush(semester);
    select(buyer, semester, course, 409);
    mvc.perform(
            post(
                    "/admin/students/{user}/semesters/{id}/registrations",
                    buyer.getId(),
                    semester.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"courseId\":\""
                        + course.getId()
                        + "\",\"reason\":\"Approved late registration\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.selectedCount").value(1));
    assertThat(
            registration.list(buyer.getId()).getFirst().registrations().getFirst().registeredBy())
        .isEqualTo(admin.getId());
  }

  @Test
  void courseAccessOutlivesSemesterAndRefundPreservesSeparatelyBoughtAccess() throws Exception {
    final var buyer = user("Buyer", "semester-expiry@example.com");
    final var semester = semester(BigDecimal.ZERO, 18);
    final UUID passOrderId = buy(buyer, semester);
    final var course = offering(buyer, semester, true);
    select(buyer, semester, course, 200);
    final var enrollment =
        enrollmentRepository.findByUserIdAndCourseId(buyer.getId(), course.getId()).orElseThrow();
    assertThat(enrollment.getExpiresAt()).isAfter(semester.getEndsAt());
    semester.setRegistrationEndsAt(Instant.now().minusSeconds(2));
    semester.setEndsAt(Instant.now().minusSeconds(1));
    semesters.saveAndFlush(semester);
    access.refreshUser(buyer.getId());
    assertThat(enrollmentRepository.findById(enrollment.getId()).orElseThrow().getStatus())
        .isEqualTo(EnrollmentStatus.ACTIVE);
    final var independent =
        order(
            buyer,
            OrderStatus.PAID,
            com.gii.common.enums.OrderProvider.SSLCOMMERZ,
            "independent",
            BigDecimal.TEN);
    orderItem(independent, course, BigDecimal.TEN, BigDecimal.ZERO);
    paid.grant(independent.getId());
    final var passOrder = orderRepository.findById(passOrderId).orElseThrow();
    passOrder.setStatus(OrderStatus.REFUNDED);
    orderRepository.saveAndFlush(passOrder);
    refunded.revoke(passOrderId);
    assertThat(enrollmentRepository.findById(enrollment.getId()).orElseThrow().getStatus())
        .isEqualTo(EnrollmentStatus.ACTIVE);
    assertThat(registration.list(buyer.getId()).getFirst().active()).isFalse();
  }

  @Test
  void refundRevokesSemesterOnlyAccessAndRepurchaseStartsFresh() throws Exception {
    final var buyer = user("Buyer", "semester-repurchase@example.com");
    final var semester = semester(BigDecimal.ZERO, 18);
    UUID original = buy(buyer, semester);
    final var course = offering(buyer, semester, true);
    select(buyer, semester, course, 200);
    final var order = orderRepository.findById(original).orElseThrow();
    order.setStatus(OrderStatus.REFUNDED);
    orderRepository.saveAndFlush(order);
    refunded.revoke(original);
    assertThat(
            enrollmentRepository
                .findByUserIdAndCourseId(buyer.getId(), course.getId())
                .orElseThrow()
                .getStatus())
        .isEqualTo(EnrollmentStatus.REVOKED);
    UUID replacement = buy(buyer, semester);
    assertThat(replacement).isNotEqualTo(original);
    assertThat(registration.list(buyer.getId()).getFirst().selectedCount()).isZero();
    select(buyer, semester, course, 200);
    assertThat(registration.list(buyer.getId()).getFirst().selectedCount()).isEqualTo(1);
  }

  @Test
  void paymentUsesPurchasedAllowanceAndPriceSnapshot() throws Exception {
    final var buyer = user("Buyer", "semester-snapshot@example.com");
    final var semester = semester(BigDecimal.valueOf(1500), 6);
    final UUID id = buy(buyer, semester);
    semester.setCreditLimit(BigDecimal.valueOf(18));
    semester.setEnrollmentPriceBdt(BigDecimal.valueOf(2400));
    semesters.saveAndFlush(semester);
    final var order = orderRepository.findById(id).orElseThrow();
    assertThat(order.getAmountBdt()).isEqualByComparingTo("1500");
    order.setStatus(OrderStatus.PAID);
    order.setPaidAt(Instant.now());
    orderRepository.saveAndFlush(order);
    paid.grant(id);
    assertThat(registration.list(buyer.getId()).getFirst().creditLimit()).isEqualByComparingTo("6");
  }

  @Test
  void invalidPendingSemesterPurchaseCannotReachEitherPaymentProvider() throws Exception {
    final var buyer = user("Buyer", "semester-payment-guard@example.com");
    final var semester = semester(BigDecimal.TEN, 18);
    UUID orderId = buy(buyer, semester);
    semester.setEnrollmentEnabled(false);
    semesters.saveAndFlush(semester);
    for (String provider : List.of("BKASH", "SSLCOMMERZ")) {
      mvc.perform(
              post("/payments/{id}/initiate", orderId)
                  .with(authentication(studentAuth(buyer.getId())))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"provider\":\"" + provider + "\"}"))
          .andExpect(status().isConflict());
    }
    assertThat(paymentAttemptRepository.count()).isZero();
    verifyNoInteractions(bkash, sslcommerz);
  }

  @Test
  void simultaneousRegistrationsCannotExceedTheAllowance() throws Exception {
    final var buyer = user("Buyer", "semester-race@example.com");
    final var semester = semester(BigDecimal.ZERO, 3);
    buy(buyer, semester);
    final var courses = List.of(offering(buyer, semester, true), offering(buyer, semester, true));
    final var start = new CountDownLatch(1);
    final var tasks = new ArrayList<CompletableFuture<Boolean>>();
    for (final var course : courses) {
      tasks.add(
          CompletableFuture.supplyAsync(() -> {
            try {
              start.await();
              registration.register(
                  buyer.getId(), semester.getId(), course.getId(), buyer.getId(), false, null);
              return true;
            } catch (org.springframework.web.server.ResponseStatusException e) {
              assertThat(e.getStatusCode().value()).isEqualTo(409);
              return false;
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
              throw new IllegalStateException(e);
            }
          }));
    }
    start.countDown();
    assertThat(tasks.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count())
        .isEqualTo(1);
    assertThat(registration.list(buyer.getId()).getFirst().selectedCount()).isEqualTo(1);
  }

  private Semester semester(BigDecimal price, int limit) {
    Instant now = Instant.now();
    return semesters.saveAndFlush(
        Semester.builder()
            .code("SEM-" + UUID.randomUUID())
            .name("Spring semester")
            .startsAt(now.minusSeconds(86400))
            .endsAt(now.plusSeconds(2592000))
            .registrationStartsAt(now.minusSeconds(172800))
            .registrationEndsAt(now.plusSeconds(86400))
            .enrollmentEnabled(true)
            .enrollmentPriceBdt(price)
            .creditLimit(BigDecimal.valueOf(limit))
            .build());
  }

  private Course offering(User creator, Semester semester, boolean selfPaced) {
    final var course =
        course(
            "Course",
            "semester-course-" + UUID.randomUUID(),
            creator,
            PublishStatus.PUBLISHED,
            BigDecimal.TEN);
    course.setStudyMode(selfPaced ? StudyMode.SELF_PACED : StudyMode.COHORT_BASED);
    course.setSemester(selfPaced ? null : semester);
    course.setAccessDurationDays(90);
    return courseRepository.saveAndFlush(course);
  }

  private Course offeringWithCredits(User creator, Semester semester, String credits) {
    final var course = offering(creator, semester, true);
    course.getTemplate().setCredits(new BigDecimal(credits));
    courseTemplateRepository.saveAndFlush(course.getTemplate());
    return course;
  }

  private UUID buy(User buyer, Semester semester) throws Exception {
    final var result =
        mvc.perform(
                post("/student/semesters/{id}/orders", semester.getId())
                    .with(authentication(studentAuth(buyer.getId()))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return UUID.fromString(json.readTree(result).path("orderId").asText());
  }

  private void select(User buyer, Semester semester, Course course, int expected) throws Exception {
    mvc.perform(
            post("/student/semesters/{id}/registrations", semester.getId())
                .with(authentication(studentAuth(buyer.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"courseId\":\"" + course.getId() + "\"}"))
        .andExpect(status().is(expected));
  }
}
