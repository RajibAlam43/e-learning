package com.gii.api.controller;

import com.gii.api.model.request.quiz.QuizAnswerSubmissionRequest;
import com.gii.api.model.response.quiz.QuizAttemptResultResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@Tag(name = "Quiz answer drafts")
@RequestMapping("/learn/quiz-attempts/{attemptId}")
@PreAuthorize("hasRole('STUDENT') or hasRole('ADMIN')")
public interface QuizDraftApi {
  record Answers(@NotNull @Size(max = 1000) List<@Valid QuizAnswerSubmissionRequest> answers) {}

  @GetMapping("/answers")
  @Operation(summary = "Resume the student's saved answers without exposing correctness")
  Answers get(@PathVariable("attemptId") UUID attemptId, Authentication auth);

  @PutMapping("/answers")
  @Operation(summary = "Save selected answers before the server deadline")
  void save(
      @PathVariable("attemptId") UUID attemptId,
      @Valid @RequestBody Answers request,
      Authentication auth);

  @PostMapping("/finish")
  @Operation(summary = "Grade saved answers; after timeout unanswered questions score zero")
  QuizAttemptResultResponse finish(@PathVariable("attemptId") UUID attemptId, Authentication auth);
}
