package com.gii.api.controller;

import com.gii.api.model.response.quiz.QuizAttemptResultResponse;
import com.gii.api.service.quiz.QuizAttemptLifecycleService;
import com.gii.api.service.quiz.QuizAttemptResultService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Transactional
public class QuizDraftApiController implements QuizDraftApi {
  private final QuizAttemptLifecycleService lifecycle;
  private final QuizAttemptResultService results;

  @Override
  public Answers get(UUID id, Authentication auth) {
    return new Answers(lifecycle.draft(lifecycle.owned(id, auth)));
  }

  @Override
  public void save(UUID id, Answers request, Authentication auth) {
    lifecycle.save(lifecycle.owned(id, auth), request.answers(), false);
  }

  @Override
  public QuizAttemptResultResponse finish(UUID id, Authentication auth) {
    lifecycle.finish(lifecycle.owned(id, auth));
    return results.execute(id, auth);
  }
}
