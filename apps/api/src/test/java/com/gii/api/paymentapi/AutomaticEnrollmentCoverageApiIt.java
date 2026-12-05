package com.gii.api.paymentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.api.model.request.admin.SaveSemesterRequest;
import com.gii.api.model.request.payment.CheckoutRequest;
import com.gii.api.model.request.payment.CreateCheckoutOrderItemRequest;
import com.gii.api.service.academic.ProgramCourseRegistrationService;
import com.gii.api.service.academic.SemesterService;
import com.gii.api.service.academic.StudentProgramCurriculumService;
import com.gii.api.service.payment.CheckoutQuoteService;
import com.gii.api.service.payment.UnifiedCheckoutService;
import com.gii.api.service.student.StudentCollectionsService;
import com.gii.common.entity.academic.Semester;
import com.gii.common.entity.academic.SemesterEnrollment;
import com.gii.common.entity.collection.Collection;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.collection.CollectionEnrollment;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.order.Order;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.entity.user.User;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.OrderItemType;
import com.gii.common.enums.OrderProvider;
import com.gii.common.enums.OrderStatus;
import com.gii.common.enums.ProgramRegistrationStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.AcademicAchievementRepository;
import com.gii.common.repository.academic.ProgramCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.academic.SemesterRepository;
import com.gii.common.service.payment.PaidOrderEnrollmentService;
import com.gii.common.service.payment.ProgramSnapshotService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class AutomaticEnrollmentCoverageApiIt extends AbstractPaymentApiIntegrationTest {
  @Autowired private CheckoutQuoteService quotes;
  @Autowired private UnifiedCheckoutService checkout;
  @Autowired private StudentCollectionsService myPrograms;
  @Autowired private StudentProgramCurriculumService programDetails;
  @Autowired private ProgramCourseRegistrationService programRegistration;
  @Autowired private com.gii.api.service.student.FreeCourseEnrollmentService freeEnrollment;
  @Autowired private PaidOrderEnrollmentService paid;
  @Autowired private ProgramSnapshotService snapshots;
  @Autowired private SemesterRepository semesters;
  @Autowired private SemesterEnrollmentRepository passes;
  @Autowired private SemesterCourseRegistrationRepository semesterRegistrations;
  @Autowired private ProgramCourseRegistrationRepository programRegistrations;
  @Autowired private AcademicAchievementRepository achievements;
  @Autowired private SemesterService semesterService;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private org.springframework.transaction.PlatformTransactionManager transactionManager;
  @Autowired private org.springframework.test.web.servlet.MockMvc mvc;

  @AfterEach
  void cleanup() {
    jdbc.update(
        "UPDATE order_items SET coverage_program_enrollment_id=NULL,"
            + "coverage_semester_enrollment_id=NULL,coverage_credits=NULL");
    programRegistrations.deleteAll();
    semesterRegistrations.deleteAll();
    passes.deleteAll();
    achievements.deleteAll();
    jdbc.update("DELETE FROM order_course_eligibility");
    cleanupPaymentData();
    semesters.deleteAll();
  }

  @Test
  void programConfirmationIsAtomicAndRetriesDoNotDuplicateRegistrations() throws Exception {
    final var student = verified("confirm-program");
    final var semester = semester();
    final var first = offering(student, semester, "First selected");
    final var second = offering(student, semester, "Second selected");
    final var program = program(student, "Selected program", List.of(first, second));
    grantProgram(student, program);
    // Make the last course in lock order invalid, so an earlier registration must roll back.
    final var invalid = first.getId().compareTo(second.getId()) > 0 ? first : second;
    invalid.setStatus(PublishStatus.DRAFT);
    courseRepository.saveAndFlush(invalid);
    final var selected = List.of(first.getId(), second.getId());
    assertThatThrownBy(
            () -> programRegistration.confirm(student.getId(), program.getId(), selected))
        .hasMessageContaining("not published");
    assertThat(programRegistrations.count()).isZero();
    assertThat(enrollmentRepository.count()).isZero();
    invalid.setStatus(PublishStatus.PUBLISHED);
    courseRepository.saveAndFlush(invalid);
    assertThat(programRegistration.confirm(student.getId(), program.getId(), selected)).hasSize(2);
    assertThat(programRegistration.confirm(student.getId(), program.getId(), selected)).hasSize(2);
    assertThat(programRegistrations.count()).isEqualTo(2);
    assertThat(enrollmentRepository.count()).isEqualTo(2);
    final var endpoint = "/student/collections/" + program.getId() + "/registrations/confirm";
    mvc.perform(
            post(endpoint)
                .with(
                    org.springframework.security.test.web.servlet.request
                        .SecurityMockMvcRequestPostProcessors.authentication(
                        studentAuth(student.getId())))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(
                    "{\"courseIds\":[\"%s\",\"%s\"]}".formatted(first.getId(), second.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2));
    mvc.perform(
            post(endpoint)
                .with(
                    org.springframework.security.test.web.servlet.request
                        .SecurityMockMvcRequestPostProcessors.authentication(
                        studentAuth(student.getId())))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"courseIds\":[]}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void courseEnrollmentCreatesAllMatchingProgramViewsWithoutOtherCourseAccess() {
    final var student = verified("membership");
    final var first =
        course(
            "Shared course",
            "membership-shared",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.ZERO);
    final var locked =
        course(
            "Not purchased",
            "membership-locked",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(600));
    first.setStudyMode(StudyMode.SELF_PACED);
    locked.setStudyMode(StudyMode.SELF_PACED);
    courseRepository.saveAllAndFlush(List.of(first, locked));
    final var a = program(student, "Membership A", List.of(first, locked));
    final var b = program(student, "Membership B", List.of(first));
    freeEnrollment.execute(first.getId(), studentAuth(student.getId()));
    final var result = myPrograms.execute(studentAuth(student.getId()));
    assertThat(result).hasSize(2).allMatch(p -> !p.programPurchased() && !p.programAccessActive());
    assertThat(result.stream().map(p -> p.collectionId()).toList()).contains(a.getId(), b.getId());
    assertThat(collectionEnrollmentRepository.count()).isZero();
    final var completed =
        enrollmentRepository.findByUserIdAndCourseId(student.getId(), first.getId()).orElseThrow();
    completed.setCompletedAt(Instant.now());
    enrollmentRepository.saveAndFlush(completed);
    assertThat(
            programDetails.get(student.getId(), a.getId()).availableCourses().stream()
                .filter(c -> c.courseTemplateId().equals(first.getTemplate().getId()))
                .findFirst()
                .orElseThrow()
                .completed())
        .isTrue();
    assertThat(achievements.count()).isZero();

    assertThat(programDetails.get(student.getId(), a.getId()).accessActive()).isFalse();
    assertThat(
            enrollmentRepository.existsByUserIdAndCourseIdAndStatus(
                student.getId(), locked.getId(), EnrollmentStatus.ACTIVE))
        .isFalse();
    assertThatThrownBy(
            () -> programRegistration.register(student.getId(), a.getId(), locked.getId()))
        .hasMessageContaining("Program enrollment not found");
  }

  @Test
  void programThenSemesterThenCoursePricesAreAllocatedReservedAndActivatedIdempotently() {
    final var student = verified("coverage");
    final var semester = semester();
    final var first = offering(student, semester, "Program course");
    final var second = offering(student, semester, "Semester course");
    final var third = offering(student, semester, "Uncovered course");
    final var fourth = offering(student, semester, "Extra course");
    final var fifth = offering(student, semester, "Another extra course");
    grantProgram(student, program(student, "Owned program", List.of(first)));
    final var pass = pass(student, semester, BigDecimal.valueOf(4));
    final var request = purchase(List.of(first, second, third, fourth), null);
    final var quote = quotes.quote(request, studentAuth(student.getId()));
    assertThat(quote.items().stream().map(i -> i.coverage().type()).toList())
        .containsExactly("PROGRAM", "SEMESTER", "PAYMENT", "PAYMENT");
    assertThat(quote.totalAmount()).isEqualByComparingTo("1200");
    final var order =
        checkout.create(
            purchase(List.of(first, second, third, fourth), quote.totalAmount()),
            studentAuth(student.getId()));
    assertThat(order.status()).isEqualTo(OrderStatus.PENDING);
    assertThat(enrollmentRepository.count()).isZero();
    assertThat(quotes.quote(request, studentAuth(student.getId())).totalAmount())
        .isEqualByComparingTo("1200");
    assertThat(
            quotes
                .quote(purchase(List.of(fifth), null), studentAuth(student.getId()))
                .totalAmount())
        .isEqualByComparingTo("600");
    final var stored = orderRepository.findById(order.orderId()).orElseThrow();
    stored.setStatus(OrderStatus.PAID);
    stored.setPaidAt(Instant.now());
    orderRepository.saveAndFlush(stored);
    paid.grant(stored.getId());
    paid.grant(stored.getId());
    assertThat(enrollmentRepository.findByUserIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE))
        .hasSize(4);
    assertThat(programRegistrations.count()).isEqualTo(1);
    final var registered =
        semesterRegistrations.findBySemesterEnrollmentIdAndStatus(
            pass.getId(), ProgramRegistrationStatus.ACTIVE);
    assertThat(registered).hasSize(1);
    assertThat(
            registered.stream().map(r -> r.getCredits()).reduce(BigDecimal.ZERO, BigDecimal::add))
        .isEqualByComparingTo("3");
    assertThat(
            enrollmentRepository
                .findByUserIdAndCourseId(student.getId(), third.getId())
                .orElseThrow()
                .isProgramAccessManaged())
        .isFalse();
  }

  @Test
  void entirelyCoveredCheckoutEnrollsWithoutChargingOrGrantingIndependentAccess() {
    final var student = verified("included");
    final var semester = semester();
    final var course = offering(student, semester, "Included");
    pass(student, semester, BigDecimal.valueOf(18));
    final var result =
        checkout.create(purchase(List.of(course), BigDecimal.ZERO), studentAuth(student.getId()));
    assertThat(result.status()).isEqualTo(OrderStatus.PAID);
    assertThat(result.totalAmount()).isZero();
    final var enrollment =
        enrollmentRepository.findByUserIdAndCourseId(student.getId(), course.getId()).orElseThrow();
    assertThat(enrollment.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
    assertThat(enrollment.isIndependentAccessAvailable()).isFalse();
    assertThat(semesterRegistrations.count()).isEqualTo(1);
  }

  @ParameterizedTest
  @ValueSource(longs = {123456789, 123456123})
  void missingSemesterPriceDefaultsAndOverlappingEnrollmentWindowsAreRejected(long nanos) {
    // Exercise both rounding directions even on machines with a coarser clock.
    final var now = Instant.now().truncatedTo(ChronoUnit.SECONDS).plusNanos(nanos);
    final var request =
        new SaveSemesterRequest(
            "FIRST",
            "First",
            now,
            now.plusSeconds(86400L * 100),
            now.minusSeconds(100),
            now.plusSeconds(86400),
            true,
            null,
            BigDecimal.valueOf(18));
    final var saved = semesterService.save(null, request);
    assertThat(saved.enrollmentPriceBdt()).isEqualByComparingTo("7500");
    assertThat(saved.startsAt()).isEqualTo(now.truncatedTo(ChronoUnit.MICROS));
    assertThat(saved.endsAt())
        .isEqualTo(now.plusSeconds(86400L * 100).truncatedTo(ChronoUnit.MICROS));
    assertThat(saved.registrationStartsAt())
        .isEqualTo(now.minusSeconds(100).truncatedTo(ChronoUnit.MICROS));
    assertThat(saved.registrationEndsAt())
        .isEqualTo(now.plusSeconds(86400).truncatedTo(ChronoUnit.MICROS));
    assertThat(semesters.findById(saved.semesterId()).orElseThrow().getRegistrationEndsAt())
        .isEqualTo(saved.registrationEndsAt());
    assertThatThrownBy(() ->
            semesterService.save(
                null,
                new SaveSemesterRequest(
                    "SECOND",
                    "Second",
                    request.startsAt(),
                    request.endsAt(),
                    request.registrationStartsAt(),
                    request.registrationEndsAt(),
                    true,
                    null,
                    BigDecimal.valueOf(18))))
        .hasMessageContaining("overlapping enrollment window");
    semesterService.save(
        null,
        new SaveSemesterRequest(
            "THIRD",
            "Third",
            request.startsAt(),
            request.endsAt(),
            request.registrationEndsAt(),
            request.registrationEndsAt().plusSeconds(86400),
            true,
            null,
            BigDecimal.valueOf(18)));
    assertThat(semesters.count()).isEqualTo(2);
  }

  private User verified(String label) {
    var user = user("Student", label + "@example.test");
    user.setEmailVerifiedAt(Instant.now());
    return userRepository.saveAndFlush(user);
  }

  private Course offering(User student, Semester semester, String title) {
    var course =
        course(
            title,
            UUID.randomUUID().toString(),
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(600));
    course.setStudyMode(StudyMode.SELF_PACED);
    course.setSemester(semester);
    return courseRepository.saveAndFlush(course);
  }

  private Collection program(User student, String title, List<Course> courses) {
    var program =
        collection(
            title,
            UUID.randomUUID().toString(),
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(6000));
    program.setRequiredCredits(courses.size() * 3);
    program.setElectiveCreditLimit(0);
    program.setExpectedDurationMonths(12);
    collectionRepository.saveAndFlush(program);
    for (int i = 0; i < courses.size(); i++) {
      collectionCourseRepository.saveAndFlush(
          CollectionCourse.builder()
              .collection(program)
              .course(courses.get(i))
              .template(courses.get(i).getTemplate())
              .position(i + 1)
              .curriculumSemester(1)
              .build());
    }
    return program;
  }

  private void grantProgram(User user, Collection program) {
    var order = paidOrder(user);
    var snapshot =
        new org.springframework.transaction.support.TransactionTemplate(transactionManager)
            .execute(status ->
                snapshots.capture(
                    program,
                    collectionCourseRepository.findByCollection_IdOrderByPositionAsc(
                        program.getId())));
    var item =
        orderItemRepository.saveAndFlush(
            OrderItem.builder()
                .order(order)
                .itemType(OrderItemType.COLLECTION)
                .collection(program)
                .titleSnapshot(program.getTitle())
                .priceBdt(BigDecimal.valueOf(6000))
                .programSnapshot(snapshot)
                .build());
    collectionEnrollmentRepository.saveAndFlush(
        CollectionEnrollment.builder()
            .user(user)
            .collection(program)
            .sourceOrderItem(item)
            .programSnapshot(snapshot)
            .status(EnrollmentStatus.ACTIVE)
            .enrolledAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(86400L * 365))
            .build());
  }

  private SemesterEnrollment pass(User user, Semester semester, BigDecimal credits) {
    var item =
        orderItemRepository.saveAndFlush(
            OrderItem.builder()
                .order(paidOrder(user))
                .itemType(OrderItemType.SEMESTER)
                .semester(semester)
                .semesterCreditLimit(credits)
                .titleSnapshot(semester.getName())
                .priceBdt(BigDecimal.valueOf(3000))
                .build());
    return passes.saveAndFlush(
        SemesterEnrollment.builder()
            .user(user)
            .semester(semester)
            .sourceOrderItem(item)
            .creditLimit(credits)
            .status(EnrollmentStatus.ACTIVE)
            .enrolledAt(Instant.now())
            .build());
  }

  private Order paidOrder(User user) {
    return orderRepository.saveAndFlush(
        Order.builder()
            .user(user)
            .amountBdt(BigDecimal.valueOf(3000))
            .currency("BDT")
            .provider(OrderProvider.SSLCOMMERZ)
            .status(OrderStatus.PAID)
            .paidAt(Instant.now())
            .build());
  }

  private Semester semester() {
    var now = Instant.now();
    return semesters.saveAndFlush(
        Semester.builder()
            .code(UUID.randomUUID().toString())
            .name("Current")
            .startsAt(now.minusSeconds(1000))
            .endsAt(now.plusSeconds(86400L * 100))
            .registrationStartsAt(now.minusSeconds(1000))
            .registrationEndsAt(now.plusSeconds(86400L * 30))
            .enrollmentEnabled(true)
            .enrollmentPriceBdt(BigDecimal.valueOf(3000))
            .build());
  }

  private CheckoutRequest purchase(List<Course> courses, BigDecimal expected) {
    return new CheckoutRequest(
        courses.stream()
            .map(c -> new CreateCheckoutOrderItemRequest(OrderItemType.COURSE, c.getId(), null))
            .toList(),
        null,
        null,
        expected,
        true);
  }
}
