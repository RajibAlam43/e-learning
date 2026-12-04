package com.gii.api.quizapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.PublishStatus;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class QuizDeadlineDraftApiIt extends AbstractQuizApiIntegrationTest {
  @Autowired MockMvc mvc;

  @AfterEach
  void cleanup() {
    cleanupQuizData();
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
