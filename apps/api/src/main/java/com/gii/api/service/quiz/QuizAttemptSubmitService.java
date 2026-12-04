package com.gii.api.service.quiz;

import com.gii.api.model.request.quiz.SubmitQuizAttemptRequest;
import com.gii.api.model.response.quiz.QuizAttemptResultResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class QuizAttemptSubmitService {
  private final QuizAttemptLifecycleService lifecycle;
  private final QuizAttemptResultService results;

  public QuizAttemptResultResponse execute(
      UUID id, SubmitQuizAttemptRequest request, Authentication auth) {
    var attempt = lifecycle.owned(id, auth);
    if (attempt.getSubmittedAt() != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attempt already submitted");
    }
    if (!lifecycle.expired(attempt)) {
      lifecycle.save(attempt, request.answers(), true);
    }
    lifecycle.finish(attempt);
    return results.execute(id, auth);
  }
}
