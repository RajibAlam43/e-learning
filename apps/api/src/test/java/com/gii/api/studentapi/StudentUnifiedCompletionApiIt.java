package com.gii.api.studentapi;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.api.service.certificate.CertificateDocumentService;
import com.gii.api.service.certificate.CertificateDocumentService.StoredCertificateDocument;
import com.gii.common.entity.course.SectionItem;
import com.gii.common.entity.live.LiveClassAttendance;
import com.gii.common.entity.live.LiveClassSlot;
import com.gii.common.entity.quiz.QuizAttempt;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.LiveClassStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.SectionItemType;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

class StudentUnifiedCompletionApiIt extends AbstractStudentApiIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Autowired
  private com.gii.common.repository.academic.AcademicAchievementRepository academicAchievements;

  @MockitoBean private CertificateDocumentService certificateDocumentService;

  @BeforeEach
  void mockCertificateUpload() {
    when(certificateDocumentService.generateAndUpload(any(), any(), any()))
        .thenReturn(new StoredCertificateDocument(null, "certificates/test/completion.pdf", 1024));
  }

  @AfterEach
  void cleanup() {
    cleanupStudentData();
  }

  @Test
  void exhaustedFailedQuizCompletesCourseAndAllowsCertificateAndCredits() throws Exception {
    var creator = user("Quiz Creator", "exhausted-creator@example.com");
    var student = user("Quiz Student", "exhausted-student@example.com");
    var course = course("Exhausted Quiz", "exhausted-quiz", creator, PublishStatus.PUBLISHED);
    var section = section(course, 1, PublishStatus.PUBLISHED);
    var quiz = quiz(course, section, 1, PublishStatus.PUBLISHED, "Two attempts");
    quiz.setMaxAttempts(2);
    quizRepository.saveAndFlush(quiz);
    var enrollment = enrollment(student, course, EnrollmentStatus.ACTIVE, null);
    quizAttemptRepository.saveAndFlush(
        QuizAttempt.builder()
            .quiz(quiz)
            .user(student)
            .enrollment(enrollment)
            .attemptNo(1)
            .scorePct(30)
            .passed(false)
            .startedAt(Instant.now().minusSeconds(20))
            .submittedAt(Instant.now().minusSeconds(10))
            .build());
    var last =
        quizAttemptRepository.saveAndFlush(
            QuizAttempt.builder()
                .quiz(quiz)
                .user(student)
                .enrollment(enrollment)
                .attemptNo(2)
                .startedAt(Instant.now())
                .build());
    mockMvc
        .perform(
            get("/student/courses/{id}", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedItems").value(0))
        .andExpect(jsonPath("$.sections[0].quizzes[0].completed").value(false));
    last.setSubmittedAt(Instant.now());
    last.setScorePct(40);
    last.setPassed(false);
    quizAttemptRepository.saveAndFlush(last);
    mockMvc
        .perform(
            get("/student/courses/{id}", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completionPercentage").value(100.0))
        .andExpect(jsonPath("$.sections[0].quizzes[0].completed").value(true));
    mockMvc
        .perform(
            post("/student/courses/{id}/certificate", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.wasEligible").value(true));
    org.assertj.core.api.Assertions.assertThat(
            academicAchievements.findByUserIdOrderByAchievedAtDesc(student.getId()))
        .hasSize(1);
    org.assertj.core.api.Assertions.assertThat(
            quizAttemptRepository.findById(last.getId()).orElseThrow().getPassed())
        .isFalse();
  }

  @Test
  void allProgressViewsCountLessonsQuizzesAndCompletedLiveClassesConsistently() throws Exception {
    var creator = user("Creator", "completion-creator@example.com");
    var student = user("Student", "completion-student@example.com");
    var course = course("Completion Course", "completion-course", creator, PublishStatus.PUBLISHED);
    var section = section(course, 1, PublishStatus.PUBLISHED);
    var completedLesson = lesson(course, section, 1, PublishStatus.PUBLISHED, false);
    final var pendingLesson = lesson(course, section, 2, PublishStatus.PUBLISHED, false);
    final var passedQuiz = quiz(course, section, 3, PublishStatus.PUBLISHED, "Passed Quiz");
    final var failedQuiz = quiz(course, section, 4, PublishStatus.PUBLISHED, "Failed Quiz");
    var attendedLiveClass =
        liveClass(
            course,
            section,
            completedLesson,
            creator,
            LiveClassStatus.COMPLETED,
            Instant.now().minusSeconds(7200),
            Instant.now().minusSeconds(3600),
            "https://live.test/completed");
    var courseEnrollment = enrollment(student, course, EnrollmentStatus.ACTIVE, null);
    completedProgress(student, completedLesson);
    attendance(student, attendedLiveClass);
    Instant attemptStartedAt = Instant.now().minusSeconds(1);
    quizAttemptRepository.save(
        QuizAttempt.builder()
            .quiz(passedQuiz)
            .user(student)
            .enrollment(courseEnrollment)
            .attemptNo(1)
            .scorePct(90)
            .passed(true)
            .startedAt(attemptStartedAt)
            .submittedAt(Instant.now())
            .build());
    quizAttemptRepository.save(
        QuizAttempt.builder()
            .quiz(failedQuiz)
            .user(student)
            .enrollment(courseEnrollment)
            .attemptNo(1)
            .scorePct(40)
            .passed(false)
            .startedAt(attemptStartedAt)
            .submittedAt(Instant.now())
            .build());

    mockMvc
        .perform(get("/student/courses").with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].completedLessons").value(1))
        .andExpect(jsonPath("$[0].totalLessons").value(2))
        .andExpect(jsonPath("$[0].completedItems").value(3))
        .andExpect(jsonPath("$[0].totalItems").value(5))
        .andExpect(jsonPath("$[0].completionPercentage").value(60.0));

    mockMvc
        .perform(
            get("/student/courses/{courseId}", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedLiveClasses").value(1))
        .andExpect(jsonPath("$.totalLiveClasses").value(1))
        .andExpect(jsonPath("$.completedItems").value(3))
        .andExpect(jsonPath("$.totalItems").value(5))
        .andExpect(jsonPath("$.sections[0].completedLiveClasses").value(1))
        .andExpect(jsonPath("$.sections[0].totalLiveClasses").value(1))
        .andExpect(jsonPath("$.sections[0].completedItems").value(3))
        .andExpect(jsonPath("$.sections[0].totalItems").value(5))
        .andExpect(jsonPath("$.sections[0].quizzes[0].completed").value(true))
        .andExpect(jsonPath("$.sections[0].quizzes[1].completed").value(false))
        .andExpect(jsonPath("$.sections[0].items[4].itemType").value("LIVE_CLASS"))
        .andExpect(jsonPath("$.sections[0].items[4].liveClass.attended").value(true))
        .andExpect(jsonPath("$.sections[0].items[4].liveClass.completed").value(true));

    mockMvc
        .perform(
            get("/learn/courses/{courseId}/progress", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courseId").value(course.getId().toString()))
        .andExpect(jsonPath("$.completionPercentage").value(60.0));

    mockMvc
        .perform(
            post("/student/courses/{courseId}/certificate", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isForbidden());

    completedProgress(student, pendingLesson);
    quizAttemptRepository.save(
        QuizAttempt.builder()
            .quiz(failedQuiz)
            .user(student)
            .enrollment(courseEnrollment)
            .attemptNo(2)
            .scorePct(80)
            .passed(true)
            .startedAt(Instant.now().minusSeconds(1))
            .submittedAt(Instant.now())
            .build());

    mockMvc
        .perform(
            post("/student/courses/{courseId}/certificate", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.wasEligible").value(true));
  }

  @Test
  void cancelledLiveSlotsDoNotCountAndCompletionDoesNotRequireAttendance() throws Exception {
    var creator = user("Creator", "live-completion-creator@example.com");
    var student = user("Student", "live-completion-student@example.com");
    var course = course("Live Completion", "live-completion", creator, PublishStatus.PUBLISHED);
    var section = section(course, 1, PublishStatus.PUBLISHED);
    var attended =
        liveClass(
            course,
            section,
            null,
            creator,
            LiveClassStatus.COMPLETED,
            Instant.now().minusSeconds(7200),
            Instant.now().minusSeconds(3600),
            "https://live.test/attended");
    final var neverJoined =
        liveClass(
            course,
            section,
            null,
            creator,
            LiveClassStatus.COMPLETED,
            Instant.now().minusSeconds(7200),
            Instant.now().minusSeconds(3600),
            "https://live.test/not-attended");
    final var cancelled =
        liveClass(
            course,
            section,
            null,
            creator,
            LiveClassStatus.CANCELLED,
            Instant.now().minusSeconds(7200),
            Instant.now().minusSeconds(3600),
            "https://live.test/cancelled");
    LiveClassSlot unscheduled =
        liveClassSlotRepository.save(
            LiveClassSlot.builder()
                .section(section)
                .title("Unscheduled mandatory session")
                .expectedDurationMinutes(60)
                .isMandatory(true)
                .build());
    sectionItemRepository.save(
        SectionItem.builder()
            .section(section)
            .itemType(SectionItemType.LIVE_CLASS)
            .itemId(unscheduled.getId())
            .position(4)
            .build());
    enrollment(student, course, EnrollmentStatus.ACTIVE, null);
    attendance(student, attended);
    attendance(student, attended);
    liveClassAttendanceRepository.save(
        LiveClassAttendance.builder().user(student).liveClass(neverJoined).build());
    attendance(student, cancelled);

    mockMvc
        .perform(
            get("/student/courses/{courseId}", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedLiveClasses").value(2))
        .andExpect(jsonPath("$.totalLiveClasses").value(3))
        .andExpect(jsonPath("$.completedItems").value(2))
        .andExpect(jsonPath("$.totalItems").value(3))
        .andExpect(jsonPath("$.completionPercentage").value(66.67))
        .andExpect(jsonPath("$.sections[0].items[0].liveClass.attended").value(true))
        .andExpect(jsonPath("$.sections[0].items[0].liveClass.completed").value(true))
        .andExpect(jsonPath("$.sections[0].items[1].liveClass.attended").value(false))
        .andExpect(jsonPath("$.sections[0].items[1].liveClass.completed").value(true))
        .andExpect(jsonPath("$.sections[0].items[2].liveClass.attended").value(false))
        .andExpect(jsonPath("$.sections[0].items[2].liveClass.completed").value(false))
        .andExpect(jsonPath("$.sections[0].items[3].liveClass.scheduled").value(false))
        .andExpect(jsonPath("$.sections[0].items[3].liveClass.liveClassId").doesNotExist())
        .andExpect(
            jsonPath("$.sections[0].items[3].liveClass.liveClassItemId")
                .value(unscheduled.getId().toString()));
  }

  @Test
  void collectionProgressIncludesPassedQuizItems() throws Exception {
    var creator = user("Creator", "collection-completion-creator@example.com");
    var student = user("Student", "collection-completion-student@example.com");
    var course =
        course(
            "Collection Course", "collection-completion-course", creator, PublishStatus.PUBLISHED);
    var section = section(course, 1, PublishStatus.PUBLISHED);
    var lesson = lesson(course, section, 1, PublishStatus.PUBLISHED, false);
    final var quiz = quiz(course, section, 2, PublishStatus.PUBLISHED, "Collection Quiz");
    var collection =
        collection("Completion Pack", "completion-pack", creator, PublishStatus.PUBLISHED);
    collectionCourse(collection, course, 1, true);
    collectionEnrollment(student, collection, EnrollmentStatus.ACTIVE, null);
    completedProgress(student, lesson);
    var courseEnrollment =
        enrollmentRepository.findByUserIdAndCourseId(student.getId(), course.getId()).orElseThrow();
    quizAttemptRepository.save(
        QuizAttempt.builder()
            .quiz(quiz)
            .user(student)
            .enrollment(courseEnrollment)
            .attemptNo(1)
            .scorePct(85)
            .passed(true)
            .startedAt(Instant.now().minusSeconds(1))
            .submittedAt(Instant.now())
            .build());

    mockMvc
        .perform(get("/student/collections").with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].completedLessons").value(1))
        .andExpect(jsonPath("$[0].totalLessons").value(1))
        .andExpect(jsonPath("$[0].completedItems").value(2))
        .andExpect(jsonPath("$[0].totalItems").value(2))
        .andExpect(jsonPath("$[0].progressPercentage").value(100.0));

    mockMvc
        .perform(
            get("/student/collections/{collectionId}", collection.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedItems").value(2))
        .andExpect(jsonPath("$.totalItems").value(2))
        .andExpect(jsonPath("$.courses[0].completedItems").value(2));
  }

  @Test
  void draftSectionsAndDraftItemsDoNotContributeToCompletion() throws Exception {
    var creator = user("Creator", "completion-draft-creator@example.com");
    final var student = user("Student", "completion-draft-student@example.com");
    var course = course("Draft Items", "draft-items", creator, PublishStatus.PUBLISHED);
    var publishedSection = section(course, 1, PublishStatus.PUBLISHED);
    var draftSection = section(course, 2, PublishStatus.DRAFT);
    final var visibleLesson = lesson(course, publishedSection, 1, PublishStatus.PUBLISHED, false);
    lesson(course, publishedSection, 2, PublishStatus.DRAFT, false);
    lesson(course, draftSection, 1, PublishStatus.PUBLISHED, false);
    quiz(course, draftSection, 2, PublishStatus.PUBLISHED, "Hidden Quiz");
    enrollment(student, course, EnrollmentStatus.ACTIVE, null);
    completedProgress(student, visibleLesson);

    mockMvc
        .perform(
            get("/learn/courses/{courseId}/progress", course.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courseId").value(course.getId().toString()))
        .andExpect(jsonPath("$.completionPercentage").value(100.0));
  }
}
