package com.gii.api.quizapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.api.model.request.quiz.QuizAnswerSubmissionRequest;
import com.gii.api.model.request.quiz.SubmitQuizAttemptRequest;
import com.gii.api.service.quiz.QuizAttemptLifecycleService;
import com.gii.api.service.quiz.QuizAttemptSubmitService;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.PublishStatus;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class QuizDeadlineDraftApiIt extends AbstractQuizApiIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired private QuizAttemptLifecycleService lifecycle;
  @Autowired private QuizAttemptSubmitService submit;
  @Autowired private org.springframework.transaction.PlatformTransactionManager transactions;

  @AfterEach
  void cleanup() {
    cleanupQuizData();
  }

  @Test
  void queuedDraftRefreshesPreloadedAttemptAndCannotRewriteGradedAnswers() throws Exception {
    final var student = user("Concurrent Student", "concurrent-draft@example.test");
    var course = course("Concurrent quiz", "concurrent-quiz", student, PublishStatus.PUBLISHED);
    var section = section(course, 1, PublishStatus.PUBLISHED);
    var lesson = lesson(course, section, 1, PublishStatus.PUBLISHED);
    enrollment(student, course, EnrollmentStatus.ACTIVE, Instant.now().plusSeconds(3600));
    var quiz = quiz(course, lesson, "Concurrent quiz", PublishStatus.PUBLISHED, 60, 3, 600);
    final var question = question(quiz, 1, "Question", 1);
    final var correct = choice(question, "Correct", true);
    final var wrong = choice(question, "Wrong", false);
    final var attempt = attempt(quiz, student, 1, null, null, Instant.now(), null);
    var loaded = new CountDownLatch(1);
    var submitted = new CountDownLatch(1);
    try (var executor = Executors.newSingleThreadExecutor()) {
      var draft =
          executor.submit(() -> {
            try {
              new org.springframework.transaction.support.TransactionTemplate(transactions)
                  .execute(tx -> {
                    // Keep the original unsubmitted entity managed in this transaction while
                    // submission wins.
                    assertThat(
                            quizAttemptRepository
                                .findByIdAndUserId(attempt.getId(), student.getId())
                                .orElseThrow()
                                .getSubmittedAt())
                        .isNull();
                    loaded.countDown();
                    try {
                      if (!submitted.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Submission did not finish");
                      }
                    } catch (InterruptedException e) {
                      Thread.currentThread().interrupt();
                      throw new IllegalStateException(e);
                    }
                    lifecycle.save(
                        lifecycle.owned(attempt.getId(), studentAuth(student.getId())),
                        List.of(new QuizAnswerSubmissionRequest(question.getId(), wrong.getId())),
                        false);
                    return null;
                  });
              return 200;
            } catch (org.springframework.web.server.ResponseStatusException e) {
              return e.getStatusCode().value();
            }
          });
      try {
        assertThat(loaded.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(
                submit
                    .execute(
                        attempt.getId(),
                        new SubmitQuizAttemptRequest(
                            List.of(
                                new QuizAnswerSubmissionRequest(
                                    question.getId(), correct.getId()))),
                        studentAuth(student.getId()))
                    .scorePct())
            .isEqualTo(100);
      } finally {
        submitted.countDown();
      }
      assertThat(draft.get(10, TimeUnit.SECONDS)).isEqualTo(409);
    }
    var graded = quizAttemptRepository.findById(attempt.getId()).orElseThrow();
    assertThat(graded.getSubmittedAt()).isNotNull();
    assertThat(graded.getScorePct()).isEqualTo(100);
    assertThat(quizAttemptAnswerRepository.findByAttemptId(attempt.getId()))
        .singleElement()
        .satisfies(answer -> assertThat(answer.getChoice().getId()).isEqualTo(correct.getId()));
  }

  @Test
  void savedAnswersAreGradedOnTimeoutRetakesContinueAndOnlyFinalAttemptRevealsAnswers()
      throws Exception {
    var student = user("Student", "deadline@example.test");
    var course = course("Deadline course", "deadline-course", student, PublishStatus.PUBLISHED);
    var section = section(course, 1, PublishStatus.PUBLISHED);
    var lesson = lesson(course, section, 1, PublishStatus.PUBLISHED);
    enrollment(student, course, EnrollmentStatus.ACTIVE, Instant.now().plusSeconds(3600));
    var quiz = quiz(course, lesson, "Timed quiz", PublishStatus.PUBLISHED, 60, 3, 60);
    var first = question(quiz, 1, "First", 5);
    final var correct = choice(first, "Correct", true);
    choice(first, "Incorrect", false);
    var second = question(quiz, 2, "Second", 5);
    choice(second, "Correct", true);
    choice(second, "Incorrect", false);
    for (int number = 1; number <= 3; number++) {
      mvc.perform(
              post("/learn/courses/{course}/quizzes/{quiz}/attempts", course.getId(), quiz.getId())
                  .with(authentication(studentAuth(student.getId()))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.attemptNumber").value(number));
      var attempt =
          quizAttemptRepository
              .findByQuizIdAndEnrollmentIdOrderByAttemptNoDesc(
                  quiz.getId(),
                  enrollmentRepository
                      .findByUserIdAndCourseId(student.getId(), course.getId())
                      .orElseThrow()
                      .getId())
              .getFirst();
      // Repeated starts resume this attempt, rather than consuming another try.
      mvc.perform(
              post("/learn/courses/{course}/quizzes/{quiz}/attempts", course.getId(), quiz.getId())
                  .with(authentication(studentAuth(student.getId()))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.attemptId").value(attempt.getId().toString()));
      mvc.perform(
              put("/learn/quiz-attempts/{id}/answers", attempt.getId())
                  .with(authentication(studentAuth(student.getId())))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      "{\"answers\":[{\"questionId\":\""
                          + first.getId()
                          + "\",\"choiceId\":\""
                          + correct.getId()
                          + "\"}]}"))
          .andExpect(status().isOk());
      mvc.perform(
              get("/learn/quiz-attempts/{id}/answers", attempt.getId())
                  .with(authentication(studentAuth(student.getId()))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.answers.length()").value(1))
          .andExpect(jsonPath("$.answers[0].isCorrect").doesNotExist());
      attempt.setStartedAt(Instant.now().minusSeconds(61));
      quizAttemptRepository.saveAndFlush(attempt);
      mvc.perform(
              post("/learn/quiz-attempts/{id}/finish", attempt.getId())
                  .with(authentication(studentAuth(student.getId()))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.scorePct").value(50))
          .andExpect(jsonPath("$.totalQuestions").value(2))
          .andExpect(jsonPath("$.answersRevealed").value(number == 3))
          .andExpect(jsonPath("$.questionResults.length()").value(number == 3 ? 2 : 0));
    }
    mvc.perform(
            post("/learn/courses/{course}/quizzes/{quiz}/attempts", course.getId(), quiz.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isBadRequest());
  }

  @Test
  void closedTabExpiresWithZeroAnswersAndLateOrOtherStudentsAnswersCannotBeInjected()
      throws Exception {
    var student = user("Student", "deadline-empty@example.test");
    var other = user("Other", "deadline-other@example.test");
    var course = course("Closed tab course", "closed-tab", student, PublishStatus.PUBLISHED);
    var section = section(course, 1, PublishStatus.PUBLISHED);
    var lesson = lesson(course, section, 1, PublishStatus.PUBLISHED);
    var enrollment =
        enrollment(student, course, EnrollmentStatus.ACTIVE, Instant.now().plusSeconds(3600));
    var quiz = quiz(course, lesson, "Timed quiz", PublishStatus.PUBLISHED, 60, 3, 60);
    var question = question(quiz, 1, "Question", 1);
    final var correct = choice(question, "Correct", true);
    var attempt = attempt(quiz, student, 1, null, null, Instant.now().minusSeconds(61), null);
    var body =
        "{\"answers\":[{\"questionId\":\""
            + question.getId()
            + "\",\"choiceId\":\""
            + correct.getId()
            + "\"}]}";
    mvc.perform(
            put("/learn/quiz-attempts/{id}/answers", attempt.getId())
                .with(authentication(studentAuth(other.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isNotFound());
    mvc.perform(
            put("/learn/quiz-attempts/{id}/answers", attempt.getId())
                .with(authentication(studentAuth(student.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isConflict());
    mvc.perform(
            get("/learn/courses/{course}/quizzes/{quiz}/attempts", course.getId(), quiz.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].status").value("GRADED"))
        .andExpect(jsonPath("$[0].scorePct").value(0));
    mvc.perform(
            post("/learn/quiz-attempts/{id}/finish", attempt.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.scorePct").value(0));
    assertThat(quizAttemptAnswerRepository.findByAttemptId(attempt.getId())).isEmpty();
    assertThat(quizAttemptRepository.countByQuizIdAndEnrollmentId(quiz.getId(), enrollment.getId()))
        .isEqualTo(1);
  }
}
