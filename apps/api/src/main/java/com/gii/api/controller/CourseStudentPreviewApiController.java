package com.gii.api.controller;

import com.gii.api.model.response.MediaPlaybackResponse;
import com.gii.api.model.response.lesson.LessonContentResponse;
import com.gii.api.model.response.quiz.QuizQuestionsResponse;
import com.gii.api.model.response.student.StudentCourseHomeResponse;
import com.gii.api.service.course.CourseStudentPreviewService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CourseStudentPreviewApiController implements CourseStudentPreviewApi {
  private final CourseStudentPreviewService service;

  @Override
  public StudentCourseHomeResponse course(UUID courseId) {
    return service.course(courseId);
  }

  @Override
  public LessonContentResponse lesson(UUID courseId, UUID lessonId) {
    return service.lesson(courseId, lessonId);
  }

  @Override
  public MediaPlaybackResponse playback(UUID courseId, UUID lessonId) {
    return service.playback(courseId, lessonId);
  }

  @Override
  public QuizQuestionsResponse quiz(UUID courseId, UUID quizId) {
    return service.quiz(courseId, quizId);
  }
}
