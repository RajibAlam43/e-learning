package com.gii.api.service.quiz;

import com.gii.api.model.request.quiz.QuizAnswerSubmissionRequest;
import com.gii.api.service.progress.EnrollmentCompletionService;
import com.gii.api.service.student.StudentLearningStreakTrackerService;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.entity.quiz.Quiz;
import com.gii.common.entity.quiz.QuizAttempt;
import com.gii.common.entity.quiz.QuizAttemptAnswer;
import com.gii.common.entity.quiz.QuizAttemptAnswerId;
import com.gii.common.entity.quiz.QuizChoice;
import com.gii.common.entity.quiz.QuizQuestion;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.quiz.QuizAttemptAnswerRepository;
import com.gii.common.repository.quiz.QuizAttemptRepository;
import com.gii.common.repository.quiz.QuizChoiceRepository;
import com.gii.common.repository.quiz.QuizQuestionRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Authoritative answer drafts and deadline grading. Late requests never change saved answers. */
@Service
@RequiredArgsConstructor
@Transactional
public class QuizAttemptLifecycleService {
  private final QuizAccessService access;
  private final QuizAttemptRepository attempts;
  private final QuizAttemptAnswerRepository answers;
  private final QuizQuestionRepository questions;
  private final QuizChoiceRepository choices;
  private final EnrollmentRepository enrollments;
  private final StudentLearningStreakTrackerService streaks;
  private final EnrollmentCompletionService completion;
  private final EntityManager entityManager;

  public QuizAttempt owned(UUID id, Authentication auth) {
    UUID userId = access.requireCurrentUserId(auth);
    var attempt =
        attempts
            .findByIdAndUserId(id, userId)
            .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Attempt not found"));
    var enrollment = access.requireActiveAttemptEnrollment(userId, attempt);
    lock(enrollment);
    return lockedAttempt(attempt);
  }

  private QuizAttempt lockedAttempt(QuizAttempt attempt) {
    // A locking query can return this transaction's previously loaded, stale entity.
    // Refresh while acquiring the row lock so submission and draft checks use committed state.
    entityManager.refresh(attempt, LockModeType.PESSIMISTIC_WRITE);
    return attempt;
  }

  public void lock(Enrollment enrollment) {
    enrollments
        .findByUserIdAndCourseIdForUpdate(
            enrollment.getUser().getId(), enrollment.getCourse().getId())
        .orElseThrow();
  }

  public boolean expired(QuizAttempt attempt) {
    return attempt.getQuiz().getTimeLimitSec() != null
        && !Instant.now()
            .isBefore(attempt.getStartedAt().plusSeconds(attempt.getQuiz().getTimeLimitSec()));
  }

  public void expire(Quiz quiz, Enrollment enrollment) {
    lock(enrollment);
    for (var row :
        attempts.findByQuizIdAndEnrollmentIdOrderByAttemptNoDesc(
            quiz.getId(), enrollment.getId())) {
      if (row.getSubmittedAt() == null && expired(row)) {
        var attempt = lockedAttempt(row);
        finish(attempt);
      }
    }
  }

  public List<QuizAnswerSubmissionRequest> draft(QuizAttempt attempt) {
    return answers.findByAttemptId(attempt.getId()).stream()
        .map(a -> new QuizAnswerSubmissionRequest(a.getQuestion().getId(), a.getChoice().getId()))
        .toList();
  }

  public void save(
      QuizAttempt attempt, List<QuizAnswerSubmissionRequest> submitted, boolean requireAll) {
    if (attempt.getSubmittedAt() != null || expired(attempt)) {
      throw error(
          HttpStatus.CONFLICT,
          "This attempt has ended. Review the result or start your next attempt");
    }
    var allQuestions = questions.findByQuizIdOrderByPositionAsc(attempt.getQuiz().getId());
    var byId = allQuestions.stream().collect(Collectors.toMap(QuizQuestion::getId, q -> q));
    var allChoices =
        choices.findByQuestionIdIn(new ArrayList<>(byId.keySet())).stream()
            .collect(Collectors.toMap(QuizChoice::getId, c -> c));
    var ids = new HashSet<UUID>();
    for (var answer : submitted) {
      if (!ids.add(answer.questionId())) {
        throw error(HttpStatus.BAD_REQUEST, "Duplicate answer for question");
      }
      if (!byId.containsKey(answer.questionId())) {
        throw error(HttpStatus.BAD_REQUEST, "Answer contains invalid question");
      }
      var choice = allChoices.get(answer.choiceId());
      if (choice == null || !choice.getQuestion().getId().equals(answer.questionId())) {
        throw error(HttpStatus.BAD_REQUEST, "Answer choice does not belong to question");
      }
    }
    if (requireAll && submitted.size() != allQuestions.size()) {
      throw error(HttpStatus.BAD_REQUEST, "All quiz questions must be answered");
    }
    // Keep replacement snapshots atomic and serialized with grading.
    answers.deleteByAttemptId(attempt.getId());
    answers.flush();
    answers.saveAllAndFlush(
        submitted.stream()
            .map(a ->
                QuizAttemptAnswer.builder()
                    .id(
                        QuizAttemptAnswerId.builder()
                            .attemptId(attempt.getId())
                            .questionId(a.questionId())
                            .build())
                    .attempt(attempt)
                    .question(byId.get(a.questionId()))
                    .choice(allChoices.get(a.choiceId()))
                    .build())
            .toList());
  }

  public void finish(QuizAttempt attempt) {
    if (attempt.getSubmittedAt() != null) {
      return;
    }
    var all = questions.findByQuizIdOrderByPositionAsc(attempt.getQuiz().getId());
    var saved = answers.findByAttemptId(attempt.getId());
    boolean timedOut = expired(attempt);
    if (!timedOut && saved.size() != all.size()) {
      throw error(HttpStatus.BAD_REQUEST, "All quiz questions must be answered");
    }
    int total = all.stream().mapToInt(QuizQuestion::getPoints).sum();
    int earned =
        saved.stream()
            .filter(a -> Boolean.TRUE.equals(a.getChoice().getIsCorrect()))
            .mapToInt(a -> a.getQuestion().getPoints())
            .sum();
    int score = total == 0 ? 0 : (int) Math.round(earned * 100.0 / total);
    Instant at =
        timedOut
            ? attempt.getStartedAt().plusSeconds(attempt.getQuiz().getTimeLimitSec())
            : Instant.now();
    attempt.setSubmittedAt(at);
    attempt.setScorePct(score);
    attempt.setPassed(score >= attempt.getQuiz().getPassingScorePct());
    attempts.saveAndFlush(attempt);
    if (!saved.isEmpty()) {
      streaks.recordActivity(attempt.getUser().getId(), at);
    }
    completion.refresh(attempt.getUser().getId(), attempt.getEnrollment().getCourse().getId());
  }

  private ResponseStatusException error(HttpStatus status, String message) {
    return new ResponseStatusException(status, message);
  }
}
