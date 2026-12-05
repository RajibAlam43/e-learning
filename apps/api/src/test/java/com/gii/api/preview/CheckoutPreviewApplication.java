package com.gii.api.preview;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.gii.api.GiiApiApplication;
import com.gii.api.service.payment.PaymentFlowSupportService;
import com.gii.api.service.payment.bkash.BkashCheckoutService;
import com.gii.api.service.payment.sslcommerz.SslcommerzCheckoutService;
import com.gii.api.service.security.JwtAuthenticationFilter;
import com.gii.api.service.util.EmailJobPublisherService;
import com.gii.api.service.util.SmsJobPublisherService;
import com.gii.api.testsupport.CourseTestData;
import com.gii.common.dto.EmailJobMessage;
import com.gii.common.dto.SmsJobMessage;
import com.gii.common.entity.academic.Semester;
import com.gii.common.entity.collection.Collection;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.user.User;
import com.gii.common.entity.user.UserRole;
import com.gii.common.entity.user.UserRoleId;
import com.gii.common.enums.CollectionType;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.SemesterRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.course.CourseTemplateRepository;
import com.gii.common.repository.user.RoleRepository;
import com.gii.common.repository.user.UserRepository;
import com.gii.common.repository.user.UserRoleRepository;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Loopback-only preview. Test sources and adapters are never packaged in the API image. */
public class CheckoutPreviewApplication {
  static final Map<String, String> CODES = new ConcurrentHashMap<>();
  static final Map<String, Object> LINKS = new ConcurrentHashMap<>();

  private static User previewUser(
      UserRepository users,
      UserRoleRepository links,
      RoleRepository roles,
      org.springframework.security.crypto.password.PasswordEncoder encoder,
      String email,
      String name) {
    return users
        .findByEmail(email)
        .orElseGet(() -> {
          final var user =
              users.saveAndFlush(
                  User.builder()
                      .fullName(name)
                      .email(email)
                      .emailVerifiedAt(Instant.now())
                      .passwordHash(encoder.encode("Learning123"))
                      .build());
          final var role = roles.findByName("STUDENT").orElseThrow();
          links.saveAndFlush(
              UserRole.builder()
                  .user(user)
                  .role(role)
                  .id(UserRoleId.builder().userId(user.getId()).roleId(role.getId()).build())
                  .build());
          return user;
        });
  }

  private static void grantPreviewProgram(
      User user,
      Collection program,
      CollectionCourseRepository curriculum,
      com.gii.common.repository.collection.CollectionEnrollmentRepository programs,
      com.gii.common.repository.order.OrderRepository orders,
      com.gii.common.repository.order.OrderItemRepository items,
      com.gii.common.service.payment.ProgramSnapshotService snapshots) {
    if (programs.findByUserIdAndCollectionId(user.getId(), program.getId()).isPresent()) {
      return;
    }
    final var order =
        orders.saveAndFlush(
            com.gii.common.entity.order.Order.builder()
                .user(user)
                .amountBdt(program.getPriceBdt())
                .currency("BDT")
                .provider(com.gii.common.enums.OrderProvider.SSLCOMMERZ)
                .status(com.gii.common.enums.OrderStatus.PAID)
                .paidAt(Instant.now())
                .build());
    final var snapshot =
        snapshots.capture(
            program, curriculum.findByCollection_IdOrderByPositionAsc(program.getId()));
    final var line =
        items.saveAndFlush(
            com.gii.common.entity.order.OrderItem.builder()
                .order(order)
                .itemType(com.gii.common.enums.OrderItemType.COLLECTION)
                .collection(program)
                .programSnapshot(snapshot)
                .titleSnapshot(program.getTitle())
                .priceBdt(program.getPriceBdt())
                .build());
    programs.saveAndFlush(
        com.gii.common.entity.collection.CollectionEnrollment.builder()
            .user(user)
            .collection(program)
            .sourceOrderItem(line)
            .programSnapshot(snapshot)
            .status(com.gii.common.enums.EnrollmentStatus.ACTIVE)
            .enrolledAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(86400L * 365))
            .build());
  }

  public static void main(String[] args) {
    final var app = new SpringApplication(GiiApiApplication.class, PreviewConfiguration.class);
    app.setAdditionalProfiles("local", "checkout-preview");
    final var properties = new LinkedHashMap<String, Object>();
    properties.put("server.address", "127.0.0.1");
    properties.put("server.port", "18080");
    properties.put("spring.datasource.url", "jdbc:postgresql://127.0.0.1:55449/checkout_preview");
    properties.put("spring.datasource.username", "postgres");
    properties.put("spring.datasource.password", "");
    properties.put("spring.flyway.enabled", "true");
    properties.put("app.jwt.secret", "dGVzdF9zZWNyZXRfdGVzdF9zZWNyZXRfdGVzdF9zZWNyZXRfMTIz");
    properties.put("auth.refresh-cookie.secure", "false");
    properties.put("payments.frontend-base-url", "http://localhost:3024/payment/result");
    properties.put(
        "app.cors.allowed-origin-patterns", "http://localhost:3024,http://127.0.0.1:3024");
    properties.put("spring.jpa.properties.hibernate.format_sql", "false");
    properties.put("logging.level.org.hibernate.SQL", "WARN");
    properties.put("spring.cloud.aws.sqs.enabled", "false");
    // Command-line properties override the local profile's placeholder credentials.
    final var options = new java.util.ArrayList<String>();
    properties.forEach((key, value) -> options.add("--" + key + "=" + value));
    app.run(options.toArray(String[]::new));
  }

  @TestConfiguration(proxyBeanMethods = false)
  @Profile("checkout-preview")
  @Import(PreviewEndpoints.class)
  public static class PreviewConfiguration {
    @Bean
    @Order(0)
    SecurityFilterChain previewSecurity(HttpSecurity http, JwtAuthenticationFilter jwt)
        throws Exception {
      return http.securityMatcher("/**")
          .csrf(c -> c.disable())
          .cors(org.springframework.security.config.Customizer.withDefaults())
          .authorizeHttpRequests(a ->
              a.requestMatchers("/public/**", "/actuator/health", "/v3/api-docs/**")
                  .permitAll()
                  .anyRequest()
                  .authenticated())
          .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class)
          .build();
    }

    @Bean
    @Primary
    EmailJobPublisherService previewEmail() {
      final var service = mock(EmailJobPublisherService.class);
      doAnswer(
              call -> {
                EmailJobMessage job = call.getArgument(0);
                if (job.verificationCode() != null) {
                  CODES.put(job.toEmail(), job.verificationCode());
                }
                return null;
              })
          .when(service)
          .publish(any());
      return service;
    }

    @Bean
    @Primary
    SmsJobPublisherService previewSms() {
      final var service = mock(SmsJobPublisherService.class);
      doAnswer(
              call -> {
                SmsJobMessage job = call.getArgument(0);
                CODES.put("+" + job.toPhoneNumber(), job.verificationCode());
                return null;
              })
          .when(service)
          .publish(any());
      return service;
    }

    @Bean
    @Primary
    BkashCheckoutService previewBkash() {
      final var service = mock(BkashCheckoutService.class);
      when(service.createPayment(any()))
          .thenAnswer(call -> {
            com.gii.common.entity.order.Order order = call.getArgument(0);
            return new BkashCheckoutService.CreatePaymentResult(
                "preview_" + order.getId(), "/__checkout-preview/pay/" + order.getId());
          });
      return service;
    }

    @Bean
    @Primary
    SslcommerzCheckoutService previewSsl() {
      final var service = mock(SslcommerzCheckoutService.class);
      when(service.isConfigured()).thenReturn(true);
      when(service.createSession(any(), any(), any(), any()))
          .thenAnswer(call -> {
            com.gii.common.entity.order.Order order = call.getArgument(0);
            return new SslcommerzCheckoutService.InitiationResult(
                "preview_" + order.getId(),
                "preview_session",
                "/__checkout-preview/pay/" + order.getId());
          });
      return service;
    }

    @Bean
    CommandLineRunner seed(
        UserRepository users,
        UserRoleRepository userRoles,
        RoleRepository roles,
        CourseTemplateRepository templates,
        CourseRepository courses,
        CollectionRepository programs,
        CollectionCourseRepository curriculum,
        SemesterRepository semesters,
        com.gii.common.repository.order.OrderRepository orders,
        com.gii.common.repository.order.OrderItemRepository orderItems,
        com.gii.common.repository.enrollment.EnrollmentRepository enrollments,
        com.gii.common.repository.academic.AcademicAchievementRepository achievements,
        com.gii.common.repository.academic.SemesterEnrollmentRepository passes,
        org.springframework.jdbc.core.JdbcTemplate jdbc,
        com.gii.common.repository.collection.CollectionEnrollmentRepository programEnrollments,
        com.gii.common.service.payment.ProgramSnapshotService snapshots,
        org.springframework.security.crypto.password.PasswordEncoder encoder,
        org.springframework.transaction.PlatformTransactionManager manager) {
      return args ->
          new TransactionTemplate(manager)
              .executeWithoutResult(tx -> {
                final var student =
                    users
                        .findByEmail("student@preview.test")
                        .orElseGet(() -> {
                          final var u =
                              users.saveAndFlush(
                                  User.builder()
                                      .fullName("Preview Student")
                                      .email("student@preview.test")
                                      .emailVerifiedAt(Instant.now())
                                      .passwordHash(encoder.encode("Learning123"))
                                      .build());
                          final var role = roles.findByName("STUDENT").orElseThrow();
                          userRoles.saveAndFlush(
                              UserRole.builder()
                                  .user(u)
                                  .role(role)
                                  .id(
                                      UserRoleId.builder()
                                          .userId(u.getId())
                                          .roleId(role.getId())
                                          .build())
                                  .build());
                          return u;
                        });
                final var semester =
                    semesters.findAll().stream()
                        .filter(s -> s.getCode().equals("PREVIEW-2026"))
                        .findFirst()
                        .orElseGet(() ->
                            semesters.saveAndFlush(
                                Semester.builder()
                                    .code("PREVIEW-2026")
                                    .name("Preview")
                                    .startsAt(Instant.now().minusSeconds(86400))
                                    .endsAt(Instant.now().plusSeconds(86400L * 120))
                                    .registrationStartsAt(Instant.now().minusSeconds(86400))
                                    .registrationEndsAt(Instant.now().plusSeconds(86400L * 30))
                                    .enrollmentEnabled(true)
                                    .creditLimit(BigDecimal.valueOf(18))
                                    .enrollmentPriceBdt(BigDecimal.valueOf(3000))
                                    .build()));
                if (semester.getName().equals("Preview semester · 18 credits")) {
                  semester.setName("Preview");
                  semesters.saveAndFlush(semester);
                }
                final var program =
                    programs.findAll().stream()
                        .filter(p -> p.getSlug().equals("preview-islamic-studies"))
                        .findFirst()
                        .orElseGet(() ->
                            programs.saveAndFlush(
                                Collection.builder()
                                    .title("Islamic Studies · Preview")
                                    .titleEn("Islamic Studies · Preview")
                                    .slug("preview-islamic-studies")
                                    .type(CollectionType.DIPLOMA)
                                    .priceBdt(BigDecimal.valueOf(12000))
                                    .requiredCredits(24)
                                    .electiveCreditLimit(0)
                                    .expectedDurationMonths(12)
                                    .status(PublishStatus.PUBLISHED)
                                    .createdBy(student)
                                    .build()));
                final var titles =
                    List.of(
                        "Foundations of Faith",
                        "Quran Studies",
                        "Arabic Reading",
                        "Prophetic Biography",
                        "Islamic History",
                        "Hadith Studies",
                        "Ethics and Character",
                        "Islamic Jurisprudence");
                for (int i = 0; i < titles.size(); i++) {
                  final int index = i;
                  String slug = "preview-course-" + (i + 1);
                  final var course =
                      courses.findAll().stream()
                          .filter(c -> c.getSlug().equals(slug))
                          .findFirst()
                          .orElseGet(() -> {
                            final var c = CourseTestData.course(titles.get(index), slug, student);
                            c.setStudyMode(StudyMode.SELF_PACED);
                            c.getTemplate().setStudyMode(StudyMode.SELF_PACED);
                            c.getTemplate().setSlug(slug + "-blueprint");
                            c.getTemplate().setStatus(PublishStatus.PUBLISHED);
                            templates.saveAndFlush(c.getTemplate());
                            c.setStatus(PublishStatus.PUBLISHED);
                            c.setSemester(semester);
                            c.setIsFree(false);
                            c.setPriceBdt(BigDecimal.valueOf(index == 7 ? 0 : 600));
                            c.setIsFree(index == 7);
                            c.setShortDescription("Local checkout and course enrollment preview.");
                            c.setLessonCount(10);
                            return courses.saveAndFlush(c);
                          });
                  if (curriculum.findByCollection_IdOrderByPositionAsc(program.getId()).stream()
                      .noneMatch(
                          r -> r.getTemplate().getId().equals(course.getTemplate().getId()))) {
                    curriculum.saveAndFlush(
                        CollectionCourse.builder()
                            .collection(program)
                            .template(course.getTemplate())
                            .course(course)
                            .position(i + 1)
                            .curriculumSemester(i < 4 ? 1 : 2)
                            .termLabel(i < 4 ? "Semester 1" : "Semester 2")
                            .build());
                  }
                  course.setWeeklyTimetable(
                      index == 0
                          ? List.of(
                              new com.gii.common.dto.course.WeeklyClassTime(
                                  "MONDAY", "09:00", "10:00"))
                          : List.of());
                  if (index == 0) {
                    course.setStudyMode(StudyMode.COHORT_BASED);
                    course.setTimezone("Asia/Dhaka");
                    course.setStartsAt(semester.getStartsAt());
                    course.setEndsAt(semester.getEndsAt());
                    final var alternate =
                        courses.findAll().stream()
                            .filter(c -> c.getSlug().equals("preview-course-1-evening"))
                            .findFirst()
                            .orElseGet(() -> {
                              final var c =
                                  CourseTestData.course(
                                      "Foundations of Faith · Evening",
                                      "preview-course-1-evening",
                                      student);
                              c.setTemplate(course.getTemplate());
                              c.setStatus(PublishStatus.PUBLISHED);
                              c.setSemester(semester);
                              c.setPriceBdt(BigDecimal.valueOf(600));
                              return c;
                            });
                    alternate.setTimezone("Asia/Dhaka");
                    alternate.setStartsAt(semester.getStartsAt());
                    alternate.setEndsAt(semester.getEndsAt());
                    alternate.setWeeklyTimetable(
                        List.of(
                            new com.gii.common.dto.course.WeeklyClassTime(
                                "MONDAY", "19:00", "20:00")));
                    courses.saveAndFlush(alternate);
                  }
                  courses.saveAndFlush(course);
                  LINKS.put(
                      "course" + (i + 1),
                      "http://localhost:3024/checkout?courseId=" + course.getId());
                }
                final var prerequisiteCourses = courses.findAll();
                final var advanced =
                    prerequisiteCourses.stream()
                        .filter(c -> c.getSlug().equals("preview-course-7"))
                        .findFirst()
                        .orElseThrow();
                final var required =
                    prerequisiteCourses.stream()
                        .filter(c -> c.getSlug().equals("preview-course-8"))
                        .findFirst()
                        .orElseThrow();
                jdbc.update(
                    "INSERT INTO course_prerequisite_links(course_template_id, "
                        + "prerequisite_template_id) "
                        + "VALUES (?, ?) ON CONFLICT DO NOTHING",
                    advanced.getTemplate().getId(),
                    required.getTemplate().getId());
                LINKS.put(
                    "semester",
                    "http://localhost:3024/checkout?semesterId="
                        + semester.getId()
                        + "&programId="
                        + program.getId());
                LINKS.put(
                    "program", "http://localhost:3024/checkout?collectionId=" + program.getId());
                LINKS.put("login", "http://localhost:3024/login");
                LINKS.put(
                    "enrollment",
                    "http://localhost:3024/student/enrollment?tab=guided&semesterId="
                        + semester.getId()
                        + "&programId="
                        + program.getId());
                final var tester =
                    previewUser(
                        users, userRoles, roles, encoder, "tester@preview.test", "Checkout Tester");
                final var returning =
                    previewUser(
                        users,
                        userRoles,
                        roles,
                        encoder,
                        "credits@preview.test",
                        "Returning Learner");
                final var passUser =
                    previewUser(
                        users,
                        userRoles,
                        roles,
                        encoder,
                        "pass@preview.test",
                        "Semester Pass Holder");
                if (orders
                    .findByUserIdAndStatus(returning.getId(), com.gii.common.enums.OrderStatus.PAID)
                    .isEmpty()) {
                  final var previous =
                      orders.saveAndFlush(
                          com.gii.common.entity.order.Order.builder()
                              .user(returning)
                              .amountBdt(BigDecimal.valueOf(1200))
                              .currency("BDT")
                              .provider(com.gii.common.enums.OrderProvider.SSLCOMMERZ)
                              .status(com.gii.common.enums.OrderStatus.PAID)
                              .paidAt(Instant.now().minusSeconds(86400L * 60))
                              .build());
                  for (int n = 1; n <= 2; n++) {
                    final int index = n;
                    final var course =
                        courses.findAll().stream()
                            .filter(c -> c.getSlug().equals("preview-course-" + index))
                            .findFirst()
                            .orElseThrow();
                    final var item =
                        orderItems.saveAndFlush(
                            com.gii.common.entity.order.OrderItem.builder()
                                .order(previous)
                                .itemType(com.gii.common.enums.OrderItemType.COURSE)
                                .course(course)
                                .titleSnapshot(course.getTitle())
                                .priceBdt(BigDecimal.valueOf(600))
                                .discountBdt(BigDecimal.ZERO)
                                .build());
                    final var enrollment =
                        enrollments.saveAndFlush(
                            com.gii.common.entity.enrollment.Enrollment.builder()
                                .user(returning)
                                .course(course)
                                .sourceOrderItem(item)
                                .enrolledAt(previous.getPaidAt())
                                .expiresAt(n == 1 ? Instant.now().minusSeconds(86400) : null)
                                .completedAt(n == 1 ? Instant.now().minusSeconds(86400L * 2) : null)
                                .build());
                    if (n == 1) {
                      achievements.saveAndFlush(
                          com.gii.common.entity.academic.AcademicAchievement.builder()
                              .userId(returning.getId())
                              .courseTemplateId(course.getTemplate().getId())
                              .sourceEnrollmentId(enrollment.getId())
                              .sourceCourseId(course.getId())
                              .courseTitle(course.getTitle())
                              .credits(BigDecimal.valueOf(3))
                              .source(com.gii.common.enums.AcademicAchievementSource.COMPLETION)
                              .achievedAt(enrollment.getCompletedAt())
                              .build());
                    }
                  }
                }
                if (passes
                    .findByUserIdAndSemesterId(passUser.getId(), semester.getId())
                    .isEmpty()) {
                  final var order =
                      orders.saveAndFlush(
                          com.gii.common.entity.order.Order.builder()
                              .user(passUser)
                              .amountBdt(BigDecimal.valueOf(3000))
                              .currency("BDT")
                              .provider(com.gii.common.enums.OrderProvider.SSLCOMMERZ)
                              .status(com.gii.common.enums.OrderStatus.PAID)
                              .paidAt(Instant.now())
                              .build());
                  final var item =
                      orderItems.saveAndFlush(
                          com.gii.common.entity.order.OrderItem.builder()
                              .order(order)
                              .itemType(com.gii.common.enums.OrderItemType.SEMESTER)
                              .semester(semester)
                              .semesterCreditLimit(BigDecimal.valueOf(18))
                              .titleSnapshot(semester.getName())
                              .priceBdt(BigDecimal.valueOf(3000))
                              .discountBdt(BigDecimal.ZERO)
                              .build());
                  passes.saveAndFlush(
                      com.gii.common.entity.academic.SemesterEnrollment.builder()
                          .user(passUser)
                          .semester(semester)
                          .sourceOrderItem(item)
                          .status(com.gii.common.enums.EnrollmentStatus.ACTIVE)
                          .enrolledAt(Instant.now())
                          .creditLimit(BigDecimal.valueOf(18))
                          .build());
                }
                final var programUser =
                    previewUser(
                        users,
                        userRoles,
                        roles,
                        encoder,
                        "program@preview.test",
                        "Program Learner");
                final var mixedUser =
                    previewUser(
                        users,
                        userRoles,
                        roles,
                        encoder,
                        "mixed@preview.test",
                        "Mixed Coverage Learner");
                final var mini =
                    programs.findAll().stream()
                        .filter(p -> p.getSlug().equals("preview-foundations"))
                        .findFirst()
                        .orElseGet(() ->
                            programs.saveAndFlush(
                                Collection.builder()
                                    .title("Foundations")
                                    .titleEn("Foundations")
                                    .slug("preview-foundations")
                                    .type(CollectionType.DIPLOMA)
                                    .priceBdt(BigDecimal.valueOf(6000))
                                    .requiredCredits(6)
                                    .electiveCreditLimit(0)
                                    .expectedDurationMonths(6)
                                    .status(PublishStatus.PUBLISHED)
                                    .createdBy(student)
                                    .build()));
                for (int i = 1; i <= 2; i++) {
                  final int index = i;
                  final var c =
                      courses.findAll().stream()
                          .filter(row -> row.getSlug().equals("preview-course-" + index))
                          .findFirst()
                          .orElseThrow();
                  if (curriculum.findByCollection_IdOrderByPositionAsc(mini.getId()).stream()
                      .noneMatch(
                          row -> row.getTemplate().getId().equals(c.getTemplate().getId()))) {
                    curriculum.saveAndFlush(
                        CollectionCourse.builder()
                            .collection(mini)
                            .course(c)
                            .template(c.getTemplate())
                            .position(index)
                            .curriculumSemester(1)
                            .termLabel("Semester 1")
                            .build());
                  }
                }
                grantPreviewProgram(
                    programUser,
                    program,
                    curriculum,
                    programEnrollments,
                    orders,
                    orderItems,
                    snapshots);
                grantPreviewProgram(
                    mixedUser, mini, curriculum, programEnrollments, orders, orderItems, snapshots);
                if (passes
                    .findByUserIdAndSemesterId(mixedUser.getId(), semester.getId())
                    .isEmpty()) {
                  final var o =
                      orders.saveAndFlush(
                          com.gii.common.entity.order.Order.builder()
                              .user(mixedUser)
                              .amountBdt(BigDecimal.valueOf(3000))
                              .currency("BDT")
                              .provider(com.gii.common.enums.OrderProvider.SSLCOMMERZ)
                              .status(com.gii.common.enums.OrderStatus.PAID)
                              .paidAt(Instant.now())
                              .build());
                  final var line =
                      orderItems.saveAndFlush(
                          com.gii.common.entity.order.OrderItem.builder()
                              .order(o)
                              .itemType(com.gii.common.enums.OrderItemType.SEMESTER)
                              .semester(semester)
                              .semesterCreditLimit(BigDecimal.valueOf(4))
                              .titleSnapshot(semester.getName())
                              .priceBdt(BigDecimal.valueOf(3000))
                              .build());
                  passes.saveAndFlush(
                      com.gii.common.entity.academic.SemesterEnrollment.builder()
                          .user(mixedUser)
                          .semester(semester)
                          .sourceOrderItem(line)
                          .status(com.gii.common.enums.EnrollmentStatus.ACTIVE)
                          .enrolledAt(Instant.now())
                          .creditLimit(BigDecimal.valueOf(4))
                          .build());
                }
                mini.setPriceBdt(BigDecimal.ZERO);
                programs.saveAndFlush(mini);
                LINKS.put("purchasedProgramAccount", "program@preview.test");
                LINKS.put("mixedCoverageAccount", "mixed@preview.test");
                LINKS.put("returningLearner", "credits@preview.test");
                LINKS.put("existingPassHolder", "pass@preview.test");
                LINKS.put("student", tester.getEmail());
                LINKS.put("password", "Learning123");
                System.out.println("Checkout preview ready: http://localhost:18080/public/preview");
              });
    }
  }

  @RestController
  @io.swagger.v3.oas.annotations.Hidden
  @Profile("checkout-preview")
  public static class PreviewEndpoints {
    private final PaymentFlowSupportService payments;
    private final TransactionTemplate tx;

    public PreviewEndpoints(
        PaymentFlowSupportService payments,
        org.springframework.transaction.PlatformTransactionManager manager) {
      this.payments = payments;
      this.tx = new TransactionTemplate(manager);
    }

    @GetMapping("/public/preview/links")
    Map<String, Object> links() {
      return LINKS;
    }

    @GetMapping("/public/preview/inbox")
    Map<String, String> inbox(@RequestParam String identifier) {
      return Map.of(
          "identifier",
          identifier,
          "code",
          CODES.getOrDefault(
              identifier.trim().toLowerCase(), "No code yet. Continue in the sign-in form first."));
    }

    @GetMapping(value = "/public/preview", produces = "text/html")
    String home() {
      final var html =
          new StringBuilder(
              "<html lang='en'><title>Checkout preview</title><body style='font:17px "
                  + "system-ui;max-width:800px;margin:60px auto;padding:20px'><h1>Checkout and "
                  + "enrollment preview</h1><p>Local test data. Payment buttons simulate gateway "
                  + "confirmation; no money is charged. Email and SMS codes appear in the local "
                  + "inbox.</p><p>Fresh checkout account: tester@preview.test · password: "
                  + "Learning123</p><p>Previous course purchases and earned credit: "
                  + "credits@preview.test. Existing semester pass: pass@preview.test. Both use "
                  + "Learning123</p><p>Purchased program: program@preview.test. Mixed "
                  + "coverage: mixed@preview.test (a 4-credit pass fixture). Same "
                  + "password.</p><ul>");
      LINKS.forEach((key, value) -> {
        if (value.toString().startsWith("http")) {
          html.append("<li style='margin:15px 0'><a href='")
              .append(value)
              .append("'>")
              .append(key)
              .append("</a></li>");
        }
      });
      return html.append(
              "</ul><form action='/public/preview/inbox'><label>Email or phone <input "
                  + "name='identifier' required></label><button>Get verification "
                  + "code</button></form></body></html>")
          .toString();
    }

    @GetMapping(value = "/public/preview/pay/{id}", produces = "text/html")
    String gateway(@PathVariable UUID id) {
      return "<html lang='en'><title>Simulated payment</title><body style='font:17px "
          + "system-ui;max-width:600px;margin:60px auto;padding:20px'><h1>Simulated "
          + "payment</h1><p>This is the local preview gateway. No money will be "
          + "charged.</p><form method='post'><button name='outcome' value='paid' "
          + "style='padding:15px'>Confirm payment</button> <button name='outcome' "
          + "value='cancelled' style='padding:15px'>Cancel "
          + "payment</button></form></body></html>";
    }

    @PostMapping("/public/preview/pay/{id}")
    ResponseEntity<Void> pay(@PathVariable UUID id, @RequestParam String outcome) {
      tx.executeWithoutResult(status -> {
        final var order = payments.requireOrder(id);
        if (outcome.equals("paid")) {
          payments.markPaidAndGrant(order);
        } else {
          payments.transitionCancelled(order);
        }
      });
      return ResponseEntity.status(303)
          .location(URI.create("http://localhost:3024/payment/result?orderId=" + id))
          .build();
    }
  }
}
