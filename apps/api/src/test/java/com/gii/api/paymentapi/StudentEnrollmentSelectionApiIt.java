package com.gii.api.paymentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.api.service.payment.PendingOrderEligibilityService;
import com.gii.common.dto.course.WeeklyClassTime;
import com.gii.common.entity.academic.Semester;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.course.CourseTemplate;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.SemesterCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.academic.SemesterRepository;
import com.gii.common.service.payment.CourseTimetableService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

class StudentEnrollmentSelectionApiIt extends AbstractPaymentApiIntegrationTest {
  @Autowired private MockMvc mvc;
  @Autowired private SemesterRepository semesters;
  @Autowired private SemesterEnrollmentRepository passes;
  @Autowired private SemesterCourseRegistrationRepository registrations;
  @Autowired private PendingOrderEligibilityService pendingEligibility;
  @Autowired private CourseTimetableService timetables;
  @Autowired private com.gii.common.service.payment.PaidOrderEnrollmentService paid;
  @Autowired private com.gii.api.service.student.FreeCourseEnrollmentService freeEnrollment;
  @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
  private final ObjectMapper json = new ObjectMapper();

  @Test
  void catalogueNamesTheUnmetPrerequisitesWithoutAllowingEnrollment() throws Exception {
    final var student = user("Student", "missing-prerequisites@example.test");
    final var semester = semester();
    final var required = cohort(student, semester, "Foundations", "09:00", "10:00");
    final var advanced = cohort(student, semester, "Advanced studies", "11:00", "12:00");
    jdbc.update(
        "INSERT INTO course_prerequisite_links(course_template_id, "
            + "prerequisite_template_id) VALUES (?, ?)",
        advanced.getTemplate().getId(),
        required.getTemplate().getId());
    final var response =
        mvc.perform(
                get("/student/enrollment/catalogue")
                    .with(authentication(studentAuth(student.getId()))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    final var rows = json.readTree(response).path("courses");
    final var row =
        java.util.stream.StreamSupport.stream(rows.spliterator(), false)
            .filter(item ->
                item.path("courseTemplateId")
                    .asText()
                    .equals(advanced.getTemplate().getId().toString()))
            .findFirst()
            .orElseThrow();
    assertThat(row.path("missingPrerequisites").get(0).path("title").asText())
        .isEqualTo("Foundations");
    assertThat(row.path("offerings").get(0).path("unavailableReason").asText())
        .isEqualTo("PREREQUISITE");
    assertThat(row.path("offerings").get(0).path("available").asBoolean()).isFalse();
  }

  @Test
  void concurrentConflictingFreeEnrollmentsCannotBothSucceed() throws Exception {
    final var student = user("Student", "enrollment-race@example.test");
    final var semester = semester();
    var a = cohort(student, semester, "First", "09:00", "10:00");
    var b = cohort(student, semester, "Second", "09:30", "10:30");
    var start = new java.util.concurrent.CountDownLatch(1);
    try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
      var tasks =
          List.of(a, b).stream()
              .map(course ->
                  executor.submit(() -> {
                    start.await();
                    try {
                      freeEnrollment.execute(course.getId(), studentAuth(student.getId()));
                      return true;
                    } catch (org.springframework.web.server.ResponseStatusException e) {
                      assertThat(e.getReason()).contains("conflict");
                      return false;
                    }
                  }))
              .toList();
      start.countDown();
      assertThat(
              tasks.stream()
                  .map(task -> {
                    try {
                      return task.get(15, java.util.concurrent.TimeUnit.SECONDS);
                    } catch (Exception e) {
                      throw new AssertionError(e);
                    }
                  })
                  .filter(Boolean::booleanValue)
                  .count())
          .isEqualTo(1);
    }
    assertThat(enrollmentRepository.findByUserIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE))
        .hasSize(1);
  }

  @Test
  void paidSemesterSelectionReservesSeatAndCallbackGrantsCoursesIdempotently() throws Exception {
    final var student = user("Student", "enrollment-paid@example.test");
    final var semester = semester();
    semester.setEnrollmentPriceBdt(BigDecimal.valueOf(1000));
    semesters.saveAndFlush(semester);
    var course = cohort(student, semester, "Limited course", "09:00", "10:00");
    course.setCapacity(1);
    courseRepository.saveAndFlush(course);
    var program =
        collection(
            "Program", "paid-program", student, PublishStatus.PUBLISHED, BigDecimal.valueOf(1000));
    member(program, course.getTemplate(), 1);
    var request =
        Map.of(
            "programId",
            program.getId(),
            "semesterLabel",
            "Semester 1",
            "semesterId",
            semester.getId(),
            "courseTemplateIds",
            List.of(course.getTemplate().getId()),
            "expectedCourseIds",
            List.of(course.getId()));
    var result =
        mvc.perform(
                post("/student/enrollment/confirm")
                    .with(authentication(studentAuth(student.getId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    UUID id = UUID.fromString(json.readTree(result).path("orderId").asText());
    assertThat(enrollmentRepository.findByUserIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE))
        .isEmpty();
    var other = user("Other", "enrollment-reservation@example.test");
    var unavailable =
        mvc.perform(
                get("/student/enrollment/catalogue")
                    .with(authentication(studentAuth(other.getId()))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(unavailable).contains("FULL");
    var order = orderRepository.findById(id).orElseThrow();
    order.setStatus(com.gii.common.enums.OrderStatus.PAID);
    order.setPaidAt(Instant.now());
    orderRepository.saveAndFlush(order);
    paid.grant(id);
    paid.grant(id);
    assertThat(enrollmentRepository.findByUserIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE))
        .hasSize(1);
    assertThat(registrations.count()).isEqualTo(1);
  }

  @Test
  void changedBatchProposalMustBeReviewedAgainAndStudentsCannotEditTimetables() throws Exception {
    final var student = user("Student", "enrollment-stale@example.test");
    final var semester = semester();
    var course = cohort(student, semester, "Course", "09:00", "10:00");
    var request =
        Map.of(
            "courseTemplateIds",
            List.of(course.getTemplate().getId()),
            "expectedCourseIds",
            List.of(UUID.randomUUID()));
    mvc.perform(
            post("/student/enrollment/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request)))
        .andExpect(status().isConflict())
        .andExpect(
            jsonPath("$.detail")
                .value(
                    "Available batches have changed."
                        + " Review the updated class times before continuing"));
    mvc.perform(
            put("/admin/courses/{courseId}/timetable", course.getId())
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"timezone\":\"UTC\",\"weeklyTimetable\":[]}"))
        .andExpect(status().isForbidden());
    assertThat(orderRepository.count()).isZero();
  }

  @AfterEach
  void cleanup() {
    jdbc.update("DELETE FROM course_prerequisite_links");
    registrations.deleteAll();
    passes.deleteAll();
    cleanupPaymentData();
    semesters.deleteAll();
  }

  @Test
  void semesterPreviewSelectsCompatibleBatchesAndFreePurchaseEnrollsExactSelection()
      throws Exception {
    final var student = user("Student", "enrollment-bulk@example.test");
    final var semester = semester();
    var first = cohort(student, semester, "Arabic morning", "09:00", "10:00");
    var alternate = cohort(student, semester, "Arabic evening", "11:00", "12:00");
    alternate.setTemplate(first.getTemplate());
    courseRepository.saveAndFlush(alternate);
    final var second = cohort(student, semester, "Quran", "09:00", "10:00");
    var self = course("Self paced", "self", student, PublishStatus.PUBLISHED, BigDecimal.ZERO);
    self.setStudyMode(StudyMode.SELF_PACED);
    courseRepository.saveAndFlush(self);
    var program =
        collection(
            "Program", "program", student, PublishStatus.PUBLISHED, BigDecimal.valueOf(1000));
    for (var course : List.of(first, second, self)) {
      member(program, course.getTemplate(), 1);
    }
    var body = new java.util.HashMap<String, Object>();
    body.put("programId", program.getId());
    body.put("semesterLabel", "Semester 1");
    body.put("semesterId", semester.getId());
    var preview = preview(student.getId(), body);
    assertThat(preview.path("errors").size()).isZero();
    assertThat(preview.path("offerings").size()).isEqualTo(3);
    var offeredIds = preview.path("offerings").findValuesAsText("courseId");
    assertThat(offeredIds)
        .contains(alternate.getId().toString(), second.getId().toString(), self.getId().toString())
        .doesNotContain(first.getId().toString());
    body.put(
        "courseTemplateIds",
        List.of(
            first.getTemplate().getId(), second.getTemplate().getId(), self.getTemplate().getId()));
    body.put("expectedCourseIds", offeredIds);
    mvc.perform(
            post("/student/enrollment/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PAID"));
    assertThat(enrollmentRepository.findByUserIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE))
        .hasSize(3);
    assertThat(passes.count()).isEqualTo(1);

    // A semester is a starting selection: deselecting Quran withdraws only that selection.
    body.put("courseTemplateIds", List.of(first.getTemplate().getId(), self.getTemplate().getId()));
    var updated = preview(student.getId(), body);
    body.put("expectedCourseIds", updated.path("offerings").findValuesAsText("courseId"));
    mvc.perform(
            post("/student/enrollment/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nextAction").value("ENROLLED"));
    assertThat(enrollmentRepository.findByUserIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE))
        .hasSize(2);
  }

  @Test
  void individualPassSelectionCanReplaceConflictsAndCompletedWithdrawalExplainsFailure()
      throws Exception {
    final var student = user("Student", "enrollment-replacement@example.test");
    final var semester = semester();
    var original = cohort(student, semester, "Original", "09:00", "10:00");
    final var replacement = cohort(student, semester, "Replacement", "09:30", "10:30");
    var body = new java.util.HashMap<String, Object>();
    body.put("semesterId", semester.getId());
    body.put("courseTemplateIds", List.of(original.getTemplate().getId()));
    body.put("expectedCourseIds", List.of(original.getId()));
    mvc.perform(
            post("/student/enrollment/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isOk());
    // No program filter: the individual tab restores the student's current selection.
    var current = preview(student.getId(), Map.of("semesterId", semester.getId()));
    assertThat(current.path("courseTemplateIds").get(0).asText())
        .isEqualTo(original.getTemplate().getId().toString());
    assertThat(current.path("availableCourseTemplateIds").toString())
        .contains(replacement.getTemplate().getId().toString());
    body.put("courseTemplateIds", List.of(replacement.getTemplate().getId()));
    body.put("expectedCourseIds", List.of(replacement.getId()));
    assertThat(preview(student.getId(), body).path("errors").size()).isZero();
    mvc.perform(
            post("/student/enrollment/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nextAction").value("ENROLLED"));
    var active =
        enrollmentRepository.findByUserIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE);
    assertThat(active).hasSize(1);
    assertThat(active.getFirst().getCourse().getId()).isEqualTo(replacement.getId());
    var completed = active.getFirst();
    completed.setCompletedAt(Instant.now());
    enrollmentRepository.saveAndFlush(completed);
    body.put("courseTemplateIds", List.of());
    body.put("expectedCourseIds", List.of());
    mvc.perform(
            post("/student/enrollment/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value("A completed course cannot be withdrawn"));
  }

  @Test
  void unavailableCoursesStayVisibleAndDoNotBlockOtherSelections() throws Exception {
    final var student = user("Student", "enrollment-unavailable@example.test");
    final var semester = semester();
    final var ready = cohort(student, semester, "Ready", "09:00", "10:00");
    var missing = cohort(student, semester, "Missing timetable", "11:00", "12:00");
    missing.setWeeklyTimetable(List.of());
    courseRepository.saveAndFlush(missing);
    var full = cohort(student, semester, "Full", "12:00", "13:00");
    full.setCapacity(1);
    courseRepository.saveAndFlush(full);
    enrollments(user("Other", "other-enrollment@example.test"), full);
    var planned =
        courseTemplateRepository.saveAndFlush(
            CourseTemplate.builder().title("Not running").build());
    var program =
        collection(
            "Program",
            "unavailable-program",
            student,
            PublishStatus.PUBLISHED,
            BigDecimal.valueOf(1000));
    for (var template :
        List.of(ready.getTemplate(), missing.getTemplate(), full.getTemplate(), planned)) {
      member(program, template, 1);
    }
    var catalogue =
        mvc.perform(
                get("/student/enrollment/catalogue")
                    .with(authentication(studentAuth(student.getId()))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(catalogue).contains("TIMETABLE_PENDING", "FULL", "Not running");
    var preview =
        preview(
            student.getId(),
            Map.of(
                "programId",
                program.getId(),
                "semesterLabel",
                "Semester 1",
                "semesterId",
                semester.getId()));
    assertThat(preview.path("courseTemplateIds").size()).isEqualTo(1);
    assertThat(preview.path("courseTemplateIds").get(0).asText())
        .isEqualTo(ready.getTemplate().getId().toString());
    assertThat(preview.path("errors").size()).isZero();
  }

  @Test
  void creditLimitAndConflictingSelectionsCannotCreateOrders() throws Exception {
    final var student = user("Student", "enrollment-conflicts@example.test");
    final var semester = semester();
    var first = cohort(student, semester, "First", "09:00", "10:00");
    final var second = cohort(student, semester, "Second", "09:30", "10:30");
    var request =
        Map.of(
            "courseTemplateIds",
            List.of(first.getTemplate().getId(), second.getTemplate().getId()));
    var conflict = preview(student.getId(), request);
    assertThat(conflict.path("errors").toString()).contains("CONFLICT");
    mvc.perform(
            post("/student/enrollment/confirm")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request)))
        .andExpect(status().isConflict());
    assertThat(orderRepository.count()).isZero();
    first.setCredits(BigDecimal.valueOf(19));
    courseRepository.saveAndFlush(first);
    var over =
        preview(
            student.getId(),
            Map.of(
                "semesterId",
                semester.getId(),
                "courseTemplateIds",
                List.of(first.getTemplate().getId())));
    assertThat(over.path("errors").toString()).contains("CREDIT_LIMIT");
  }

  @Test
  void directCheckoutAndPaymentRevalidationRejectActiveConflicts() throws Exception {
    final var student = user("Student", "enrollment-direct@example.test");
    final var semester = semester();
    var first = cohort(student, semester, "First", "09:00", "10:00");
    final var second = cohort(student, semester, "Second", "09:30", "10:30");
    first.setPriceBdt(BigDecimal.valueOf(500));
    first.setIsFree(false);
    courseRepository.saveAndFlush(first);
    second.setPriceBdt(BigDecimal.valueOf(500));
    second.setIsFree(false);
    courseRepository.saveAndFlush(second);
    var order =
        mvc.perform(
                post("/checkout/orders")
                    .with(authentication(studentAuth(student.getId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        json.writeValueAsString(
                            Map.of(
                                "items",
                                List.of(
                                    Map.of("itemType", "COURSE", "courseId", second.getId()))))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    UUID orderId = UUID.fromString(json.readTree(order).path("orderId").asText());
    enrollments(student, first);
    assertThatThrownBy(
            () -> pendingEligibility.validate(orderRepository.findById(orderId).orElseThrow()))
        .hasMessageContaining("conflict");
    mvc.perform(
            post("/checkout/orders")
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "items",
                            List.of(Map.of("itemType", "COURSE", "courseId", second.getId()))))))
        .andExpect(status().isConflict());
  }

  @Test
  void staffCanChangeTimetableButReceivesAffectedStudentWarning() throws Exception {
    final var student = user("Student", "enrollment-warnings@example.test");
    final var semester = semester();
    var first = cohort(student, semester, "First", "09:00", "10:00");
    final var second = cohort(student, semester, "Second", "11:00", "12:00");
    enrollments(student, first);
    enrollments(student, second);
    var admin =
        new UsernamePasswordAuthenticationToken(
            student.getId(), null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    mvc.perform(
            put("/admin/courses/{courseId}/timetable", second.getId())
                .with(authentication(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "timezone",
                            "Asia/Dhaka",
                            "weeklyTimetable",
                            List.of(new WeeklyClassTime("MONDAY", "09:30", "10:30"))))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.warnings[0].studentId").value(student.getId().toString()))
        .andExpect(jsonPath("$.warnings[0].otherCourseId").value(first.getId().toString()));
    assertThat(
            courseRepository
                .findById(second.getId())
                .orElseThrow()
                .getWeeklyTimetable()
                .getFirst()
                .startsAt())
        .isEqualTo("09:30");
  }

  private JsonNode preview(UUID userId, Object body) throws Exception {
    return json.readTree(
        mvc.perform(
                post("/student/enrollment/preview")
                    .with(authentication(studentAuth(userId)))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  private Semester semester() {
    var now = Instant.now();
    return semesters.saveAndFlush(
        Semester.builder()
            .code(UUID.randomUUID().toString())
            .name("Current semester")
            .startsAt(now.minusSeconds(86400))
            .endsAt(now.plusSeconds(86400L * 100))
            .registrationStartsAt(now.minusSeconds(86400))
            .registrationEndsAt(now.plusSeconds(86400L * 30))
            .enrollmentEnabled(true)
            .enrollmentPriceBdt(BigDecimal.ZERO)
            .creditLimit(BigDecimal.valueOf(18))
            .build());
  }

  private Course cohort(
      com.gii.common.entity.user.User creator,
      Semester semester,
      String title,
      String start,
      String end) {
    var course =
        course(
            title, UUID.randomUUID().toString(), creator, PublishStatus.PUBLISHED, BigDecimal.ZERO);
    course.setSemester(semester);
    course.setTimezone("Asia/Dhaka");
    course.setStartsAt(semester.getStartsAt());
    course.setEndsAt(semester.getEndsAt());
    course.setWeeklyTimetable(List.of(new WeeklyClassTime("MONDAY", start, end)));
    return courseRepository.saveAndFlush(course);
  }

  private void member(
      com.gii.common.entity.collection.Collection program, CourseTemplate template, int position) {
    collectionCourseRepository.saveAndFlush(
        CollectionCourse.builder()
            .collection(program)
            .template(template)
            .position((int) collectionCourseRepository.count() + 1)
            .termLabel("Semester 1")
            .build());
  }

  private void enrollments(com.gii.common.entity.user.User student, Course course) {
    enrollmentRepository.saveAndFlush(
        Enrollment.builder()
            .user(student)
            .course(course)
            .status(EnrollmentStatus.ACTIVE)
            .enrolledAt(Instant.now())
            .build());
  }
}
