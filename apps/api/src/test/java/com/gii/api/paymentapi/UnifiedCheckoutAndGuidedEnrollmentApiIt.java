package com.gii.api.paymentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.api.model.request.academic.GuidedEnrollmentRequest;
import com.gii.api.service.academic.GuidedEnrollmentService;
import com.gii.common.entity.academic.Semester;
import com.gii.common.entity.academic.SemesterEnrollment;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.entity.order.Order;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.OrderItemType;
import com.gii.common.enums.OrderProvider;
import com.gii.common.enums.OrderStatus;
import com.gii.common.enums.ProgramRegistrationStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class UnifiedCheckoutAndGuidedEnrollmentApiIt extends AbstractPaymentApiIntegrationTest {
  @Autowired private MockMvc mvc;
  @Autowired private com.gii.common.repository.academic.AcademicAchievementRepository achievements;
  @Autowired private GuidedEnrollmentService guided;
  @Autowired private com.gii.api.service.payment.SemesterCheckoutService semesterCheckout;
  @Autowired private com.gii.common.service.payment.PaidOrderEnrollmentService paidOrders;
  @Autowired private com.gii.common.service.payment.SemesterSelectionEnrollmentService selections;
  @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
  @Autowired private com.gii.common.repository.academic.SemesterRepository semesters;
  @Autowired private com.gii.common.repository.academic.SemesterEnrollmentRepository passes;

  @Autowired
  private com.gii.common.repository.academic.SemesterCourseRegistrationRepository registrations;

  private final ObjectMapper json = new ObjectMapper();

  @Test
  void publicTotalAndOwnershipErrorPreserveTheCourseAndPreventPayment() throws Exception {
    final var student = user("Student", "public-quote@example.test");
    student.setEmailVerifiedAt(Instant.now());
    userRepository.saveAndFlush(student);
    final var course =
        course("Course", "quote-course", student, PublishStatus.PUBLISHED, BigDecimal.valueOf(600));
    final var purchase =
        Map.of("items", List.of(Map.of("itemType", "COURSE", "courseId", course.getId())));
    final var publicQuote = quote(purchase, null);
    assertThat(publicQuote.path("totalAmount").asInt()).isEqualTo(600);
    assertThat(publicQuote.path("personalized").asBoolean()).isFalse();
    enrollmentRepository.saveAndFlush(
        Enrollment.builder()
            .user(student)
            .course(course)
            .enrolledAt(Instant.now())
            .status(EnrollmentStatus.ACTIVE)
            .build());
    final var personal = quote(purchase, student.getId());
    assertThat(personal.path("items")).hasSize(1);
    assertThat(personal.path("items").get(0).path("error").asText()).contains("access");
    mvc.perform(
            post("/checkout/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "items",
                            purchase.get("items"),
                            "expectedTotal",
                            600,
                            "agreedToTerms",
                            true))))
        .andExpect(status().isConflict());
    assertThat(orderRepository.count()).isZero();
  }

  @Test
  void zeroTotalCheckoutGrantsAccessAndChangedQuotesCannotCharge() throws Exception {
    final var student = user("Student", "zero-unified@example.test");
    student.setEmailVerifiedAt(Instant.now());
    userRepository.saveAndFlush(student);
    final var course =
        course("Free", "free-unified", student, PublishStatus.PUBLISHED, BigDecimal.ZERO);
    final var items = List.of(Map.of("itemType", "COURSE", "courseId", course.getId()));
    mvc.perform(
            post("/checkout/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("items", items, "expectedTotal", 9, "agreedToTerms", true))))
        .andExpect(status().isConflict());
    final var result =
        mvc.perform(
                post("/checkout/confirm")
                    .with(authentication(studentAuth(student.getId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        json.writeValueAsString(
                            Map.of("items", items, "expectedTotal", 0, "agreedToTerms", true))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(json.readTree(result).path("status").asText()).isEqualTo("PAID");
    assertThat(
            enrollmentRepository.existsByUserIdAndCourseIdAndStatus(
                student.getId(), course.getId(), EnrollmentStatus.ACTIVE))
        .isTrue();
  }

  @Test
  void completedExpiredStandaloneCreditsDiscountProgramButNeverBeyondActualPayment()
      throws Exception {
    final var student = user("Student", "credit-discount@example.test");
    final var course =
        course(
            "Completed",
            "completed-credit",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(100));
    final var program =
        collection(
            "Program",
            "program-credit",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(12000));
    program.setRequiredCredits(120);
    program.setElectiveCreditLimit(0);
    program.setExpectedDurationMonths(24);
    collectionRepository.saveAndFlush(program);
    collectionCourseRepository.saveAndFlush(
        CollectionCourse.builder()
            .collection(program)
            .course(course)
            .template(course.getTemplate())
            .position(1)
            .build());
    final var order =
        orderRepository.saveAndFlush(
            Order.builder()
                .user(student)
                .amountBdt(BigDecimal.valueOf(100))
                .provider(OrderProvider.SSLCOMMERZ)
                .status(OrderStatus.PAID)
                .paidAt(Instant.now().minusSeconds(99999))
                .build());
    final var item =
        orderItemRepository.saveAndFlush(
            OrderItem.builder()
                .order(order)
                .course(course)
                .itemType(OrderItemType.COURSE)
                .titleSnapshot("Completed")
                .priceBdt(BigDecimal.valueOf(100))
                .discountBdt(BigDecimal.ZERO)
                .build());
    enrollmentRepository.saveAndFlush(
        Enrollment.builder()
            .user(student)
            .course(course)
            .enrolledAt(Instant.now().minusSeconds(99999))
            .expiresAt(Instant.now().minusSeconds(100))
            .completedAt(Instant.now().minusSeconds(1000))
            .sourceOrderItem(item)
            .build());
    achievements.saveAndFlush(
        com.gii.common.entity.academic.AcademicAchievement.builder()
            .userId(student.getId())
            .courseTemplateId(course.getTemplate().getId())
            .sourceCourseId(course.getId())
            .courseTitle(course.getTitle())
            .credits(BigDecimal.valueOf(3))
            .source(com.gii.common.enums.AcademicAchievementSource.COMPLETION)
            .achievedAt(Instant.now())
            .build());
    final var result =
        quote(
            Map.of(
                "items",
                List.of(Map.of("itemType", "COLLECTION", "collectionId", program.getId()))),
            student.getId());
    assertThat(result.path("totalDiscount").asInt()).isEqualTo(100);
    assertThat(result.path("totalAmount").asInt()).isEqualTo(11900);
  }

  @Test
  void guidedEnrollmentUsesCurriculumOrderFifteenCreditsAndPreservesThreeManualCredits() {
    final var student = user("Student", "guided-fifteen@example.test");
    final var semester = semester();
    final var semesterOrder =
        orderRepository.saveAndFlush(
            Order.builder()
                .user(student)
                .amountBdt(BigDecimal.valueOf(3000))
                .provider(OrderProvider.SSLCOMMERZ)
                .status(OrderStatus.PAID)
                .paidAt(Instant.now())
                .build());
    final var semesterItem =
        orderItemRepository.saveAndFlush(
            OrderItem.builder()
                .order(semesterOrder)
                .semester(semester)
                .semesterCreditLimit(BigDecimal.valueOf(18))
                .itemType(OrderItemType.SEMESTER)
                .titleSnapshot("Current semester")
                .priceBdt(BigDecimal.valueOf(3000))
                .discountBdt(BigDecimal.ZERO)
                .build());
    final var pass =
        passes.saveAndFlush(
            SemesterEnrollment.builder()
                .user(student)
                .semester(semester)
                .sourceOrderItem(semesterItem)
                .status(EnrollmentStatus.ACTIVE)
                .creditLimit(BigDecimal.valueOf(18))
                .enrolledAt(Instant.now())
                .build());
    final var program =
        collection(
            "Program",
            "guided-program",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(12000));
    final var courses = new java.util.ArrayList<com.gii.common.entity.course.Course>();
    for (int i = 0; i < 7; i++) {
      final var c =
          course(
              "Course " + i,
              "guided-" + i,
              student,
              PublishStatus.PUBLISHED,
              BigDecimal.valueOf(600));
      c.setStudyMode(StudyMode.SELF_PACED);
      courseRepository.saveAndFlush(c);
      courses.add(c);
      collectionCourseRepository.saveAndFlush(
          CollectionCourse.builder()
              .collection(program)
              .course(c)
              .template(c.getTemplate())
              .position(7 - i)
              .curriculumSemester(i < 3 ? 1 : 2)
              .build());
    }
    final var request = new GuidedEnrollmentRequest(semester.getId(), program.getId(), null);
    final var plan = guided.preview(request, studentAuth(student.getId()));
    assertThat(plan.plannedCredits()).isEqualByComparingTo("15");
    assertThat(plan.courses().getFirst().curriculumSemester()).isEqualTo(1);
    assertThat(plan.courses().get(2).curriculumSemester()).isEqualTo(1);
    final var result =
        guided.confirm(
            new GuidedEnrollmentRequest(
                semester.getId(),
                program.getId(),
                plan.courses().stream().map(c -> c.courseId()).toList()),
            studentAuth(student.getId()));
    assertThat(result.remainingCredits()).isEqualByComparingTo("3");
    assertThat(
            registrations.findBySemesterEnrollmentIdAndStatus(
                pass.getId(), ProgramRegistrationStatus.ACTIVE))
        .hasSize(5)
        .allMatch(r -> r.isAutomaticallyAssigned());
    final var again = guided.preview(request, studentAuth(student.getId()));
    assertThat(again.courses()).isEmpty();
    assertThat(
            registrations.findBySemesterEnrollmentIdAndStatus(
                pass.getId(), ProgramRegistrationStatus.ACTIVE))
        .hasSize(5);
  }

  @Test
  void mixedSemesterCartIsRejectedBeforeCreatingAnOrder() throws Exception {
    final var student = user("Student", "mixed-unified@example.test");
    final var c =
        course("Course", "mixed-unified", student, PublishStatus.PUBLISHED, BigDecimal.TEN);
    mvc.perform(
            post("/public/checkout/quote")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "semesterId",
                            semester().getId(),
                            "items",
                            List.of(Map.of("itemType", "COURSE", "courseId", c.getId()))))))
        .andExpect(status().isBadRequest());
  }

  @Test
  void guidedAssignmentSkipsEarnedAndUnavailableCoursesAndAdvancesOnlyWithPrerequisites() {
    final var student = user("Student", "guided-progress@example.test");
    final var semester = semester();
    purchasedPass(student, semester);
    final var program =
        collection(
            "Progress program",
            "progress-program",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(3000));
    final var courses = new java.util.ArrayList<com.gii.common.entity.course.Course>();
    for (int i = 0; i < 4; i++) {
      final var c =
          course(
              "Progress " + i,
              "progress-" + i,
              student,
              i == 1 ? PublishStatus.DRAFT : PublishStatus.PUBLISHED,
              BigDecimal.TEN);
      c.setStudyMode(StudyMode.SELF_PACED);
      courseRepository.saveAndFlush(c);
      courses.add(c);
      collectionCourseRepository.saveAndFlush(
          CollectionCourse.builder()
              .collection(program)
              .course(c)
              .template(c.getTemplate())
              .position(i + 1)
              .curriculumSemester(i < 2 ? 1 : 2)
              .build());
    }
    achievements.saveAndFlush(
        com.gii.common.entity.academic.AcademicAchievement.builder()
            .userId(student.getId())
            .courseTemplateId(courses.getFirst().getTemplate().getId())
            .courseTitle("Progress 0")
            .credits(BigDecimal.valueOf(3))
            .source(com.gii.common.enums.AcademicAchievementSource.COMPLETION)
            .achievedAt(Instant.now())
            .build());
    jdbc.update(
        "INSERT INTO course_prerequisite_links(course_template_id, prerequisite_template_id) "
            + "VALUES (?, ?)",
        courses.get(2).getTemplate().getId(),
        courses.get(1).getTemplate().getId());
    jdbc.update(
        "INSERT INTO course_prerequisite_links(course_template_id, prerequisite_template_id) "
            + "VALUES (?, ?)",
        courses.get(3).getTemplate().getId(),
        courses.getFirst().getTemplate().getId());
    final var plan =
        guided.preview(
            new GuidedEnrollmentRequest(semester.getId(), program.getId(), null),
            studentAuth(student.getId()));
    assertThat(plan.courses()).hasSize(1);
    assertThat(plan.courses().getFirst().courseId()).isEqualTo(courses.get(3).getId());
    assertThat(plan.skipped()).hasSize(3);
    assertThat(plan.skipped().stream().map(c -> c.reason()).toList())
        .anyMatch(r -> r.contains("required courses"));
  }

  @Test
  void guidedPlannerTriesAnotherBatchToKeepEarlierCoursesCompatible() {
    final var student = user("Student", "guided-timetable@example.test");
    final var semester = semester();
    purchasedPass(student, semester);
    final var program =
        collection(
            "Timetable program",
            "timetable-program",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(3000));
    final var first =
        course("First", "a-original", student, PublishStatus.PUBLISHED, BigDecimal.TEN);
    final var alternative =
        com.gii.api.testsupport.CourseTestData.course(
            "First alternative", "z-alternative", student);
    alternative.setTemplate(first.getTemplate());
    alternative.setStatus(PublishStatus.PUBLISHED);
    final var second =
        course("Second", "second-batch", student, PublishStatus.PUBLISHED, BigDecimal.TEN);
    final var choices = List.of(first, alternative, second);
    final var starts = List.of("09:00", "11:00", "09:30");
    final var ends = List.of("10:00", "12:00", "10:30");
    for (int i = 0; i < choices.size(); i++) {
      final var c = choices.get(i);
      c.setSemester(semester);
      c.setStartsAt(semester.getStartsAt());
      c.setEndsAt(semester.getEndsAt());
      c.setWeeklyTimetable(
          List.of(
              new com.gii.common.dto.course.WeeklyClassTime("MONDAY", starts.get(i), ends.get(i))));
      courseRepository.saveAndFlush(c);
    }
    collectionCourseRepository.saveAndFlush(
        CollectionCourse.builder()
            .collection(program)
            .course(first)
            .template(first.getTemplate())
            .position(1)
            .curriculumSemester(1)
            .build());
    collectionCourseRepository.saveAndFlush(
        CollectionCourse.builder()
            .collection(program)
            .course(second)
            .template(second.getTemplate())
            .position(2)
            .curriculumSemester(1)
            .build());
    final var plan =
        guided.preview(
            new GuidedEnrollmentRequest(semester.getId(), program.getId(), null),
            studentAuth(student.getId()));
    assertThat(plan.courses().stream().map(c -> c.courseId()).toList())
        .containsExactly(alternative.getId(), second.getId());
    assertThat(plan.courses().getFirst().offerings().stream().map(c -> c.courseId()).toList())
        .containsExactly(alternative.getId());
    org.assertj.core.api.Assertions.assertThatThrownBy(() ->
            guided.confirm(
                new GuidedEnrollmentRequest(
                    semester.getId(), program.getId(), List.of(first.getId(), second.getId())),
                studentAuth(student.getId())))
        .hasMessageContaining("availability changed");

    second.setWeeklyTimetable(
        List.of(new com.gii.common.dto.course.WeeklyClassTime("TUESDAY", "09:30", "10:30")));
    courseRepository.saveAndFlush(second);
    final var flexible =
        guided.preview(
            new GuidedEnrollmentRequest(semester.getId(), program.getId(), null),
            studentAuth(student.getId()));
    assertThat(flexible.courses().getFirst().offerings()).hasSize(2);
    final var selectedIds = List.of(alternative.getId(), second.getId());
    final var selected =
        guided.preview(
            new GuidedEnrollmentRequest(semester.getId(), program.getId(), null, selectedIds),
            studentAuth(student.getId()));
    assertThat(selected.courses().getFirst().courseId()).isEqualTo(alternative.getId());
    guided.confirm(
        new GuidedEnrollmentRequest(semester.getId(), program.getId(), selectedIds, selectedIds),
        studentAuth(student.getId()));
    assertThat(registrations.findAll().stream().map(r -> r.getCourseId()).toList())
        .contains(alternative.getId(), second.getId())
        .doesNotContain(first.getId());
  }

  @Test
  void guidedAssignmentPreservesExistingManualRegistrationAndFillsOnlyRemainingAllowance() {
    final var student = user("Student", "guided-manual@example.test");
    final var semester = semester();
    final var pass = purchasedPass(student, semester);
    final var manual =
        course("Manual choice", "manual-choice", student, PublishStatus.PUBLISHED, BigDecimal.TEN);
    manual.setStudyMode(StudyMode.SELF_PACED);
    courseRepository.saveAndFlush(manual);
    selections.apply(
        pass, java.util.Set.of(manual.getTemplate().getId()), List.of(manual.getId()), false);
    final var program =
        collection(
            "Manual program",
            "manual-program",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(3000));
    for (int i = 0; i < 6; i++) {
      final var c =
          course(
              "Manual program " + i,
              "manual-program-" + i,
              student,
              PublishStatus.PUBLISHED,
              BigDecimal.TEN);
      c.setStudyMode(StudyMode.SELF_PACED);
      courseRepository.saveAndFlush(c);
      collectionCourseRepository.saveAndFlush(
          CollectionCourse.builder()
              .collection(program)
              .course(c)
              .template(c.getTemplate())
              .position(i + 1)
              .build());
    }
    final var request = new GuidedEnrollmentRequest(semester.getId(), program.getId(), null);
    final var plan = guided.preview(request, studentAuth(student.getId()));
    assertThat(plan.usedCredits()).isEqualByComparingTo("3");
    assertThat(plan.plannedCredits()).isEqualByComparingTo("15");
    guided.confirm(
        new GuidedEnrollmentRequest(
            semester.getId(),
            program.getId(),
            plan.courses().stream().map(c -> c.courseId()).toList()),
        studentAuth(student.getId()));
    final var active =
        registrations.findBySemesterEnrollmentIdAndStatus(
            pass.getId(), ProgramRegistrationStatus.ACTIVE);
    assertThat(active).hasSize(6);
    assertThat(
            active.stream()
                .filter(r -> !r.isAutomaticallyAssigned())
                .map(r -> r.getCourseId())
                .toList())
        .containsExactly(manual.getId());
    assertThat(guided.preview(request, studentAuth(student.getId())).remainingCredits())
        .isEqualByComparingTo("0");
  }

  private SemesterEnrollment purchasedPass(
      com.gii.common.entity.user.User student, Semester semester) {
    final var order = semesterCheckout.create(semester.getId(), studentAuth(student.getId()));
    final var entity = orderRepository.findById(order.orderId()).orElseThrow();
    entity.setStatus(OrderStatus.PAID);
    entity.setPaidAt(Instant.now());
    orderRepository.saveAndFlush(entity);
    paidOrders.grant(entity.getId());
    return passes.findByUserIdAndSemesterId(student.getId(), semester.getId()).orElseThrow();
  }

  private com.fasterxml.jackson.databind.JsonNode quote(Object request, UUID user)
      throws Exception {
    final var call =
        post("/public/checkout/quote")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(request));
    if (user != null) {
      call.with(authentication(studentAuth(user)));
    }
    return json.readTree(
        mvc.perform(call)
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  private Semester semester() {
    final var now = Instant.now();
    return semesters.saveAndFlush(
        Semester.builder()
            .code(UUID.randomUUID().toString())
            .name("Current semester")
            .startsAt(now.minusSeconds(86400))
            .endsAt(now.plusSeconds(86400L * 100))
            .registrationStartsAt(now.minusSeconds(86400))
            .registrationEndsAt(now.plusSeconds(86400L * 30))
            .enrollmentEnabled(true)
            .enrollmentPriceBdt(BigDecimal.valueOf(3000))
            .creditLimit(BigDecimal.valueOf(18))
            .build());
  }
}
