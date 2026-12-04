package com.gii.api.controller;

import com.gii.api.model.response.MediaPlaybackResponse;
import com.gii.api.model.response.lesson.LessonContentResponse;
import com.gii.api.model.response.quiz.QuizQuestionsResponse;
import com.gii.api.model.response.student.StudentCourseHomeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Tag(name = "Course student preview")
@RequestMapping("/instructor/courses/{courseId}/student-preview")
public interface CourseStudentPreviewApi {
  @GetMapping
  @Operation(
      summary = "Preview an assigned offering as a newly enrolled student without enrollment")
  StudentCourseHomeResponse course(@PathVariable UUID courseId);

  @GetMapping("/lessons/{lessonId}")
  @Operation(summary = "Preview a published, released lesson without student progress")
  LessonContentResponse lesson(@PathVariable UUID courseId, @PathVariable UUID lessonId);

  @GetMapping("/lessons/{lessonId}/playback")
  @Operation(summary = "Preview lesson media without recording playback progress")
  MediaPlaybackResponse playback(@PathVariable UUID courseId, @PathVariable UUID lessonId);

  @GetMapping("/quizzes/{quizId}")
  @Operation(summary = "Preview quiz questions without starting an attempt or revealing answers")
  QuizQuestionsResponse quiz(@PathVariable UUID courseId, @PathVariable UUID quizId);
}
