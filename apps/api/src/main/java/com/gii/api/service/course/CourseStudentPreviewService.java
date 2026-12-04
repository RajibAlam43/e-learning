package com.gii.api.service.course;

import com.gii.api.model.response.MediaPlaybackResponse;
import com.gii.api.model.response.lesson.LessonContentResponse;
import com.gii.api.model.response.quiz.QuizQuestionsResponse;
import com.gii.api.model.response.student.StudentCourseHomeResponse;
import com.gii.api.service.enrollment.CurriculumAccessService;
import com.gii.api.service.lesson.LessonAccessService;
import com.gii.api.service.lesson.LessonContentService;
import com.gii.api.service.media.MediaPlaybackService;
import com.gii.api.service.quiz.QuizAccessService;
import com.gii.api.service.quiz.QuizQuestionsService;
import com.gii.api.service.student.EnrolledCourseDetailsService;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.repository.course.CourseRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Read-only projection as a newly enrolled student; never persists an enrollment. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
public class CourseStudentPreviewService {
  private final CourseRepository courses;
  private final com.gii.common.repository.course.CourseTemplateRepository templates;
  private final com.gii.common.repository.course.LessonRepository lessons;
  private final com.gii.common.repository.quiz.QuizRepository quizzes;
  private final EnrolledCourseDetailsService courseDetails;
  private final LessonAccessService lessonAccess;
  private final LessonContentService lessonContent;
  private final MediaPlaybackService media;
  private final QuizAccessService quizAccess;
  private final QuizQuestionsService questions;
  private final CurriculumAccessService curriculumAccess;

  public StudentCourseHomeResponse course(UUID courseId) {
    return courseDetails.preview(enrollment(courseId));
  }

  public LessonContentResponse lesson(UUID courseId, UUID lessonId) {
    var lesson = previewLesson(courseId, lessonId);
    return lessonContent.preview(lesson, enrollment(courseId));
  }

  public MediaPlaybackResponse playback(UUID courseId, UUID lessonId) {
    var lesson = previewLesson(courseId, lessonId);
    return media.preview(lesson, enrollment(courseId));
  }

  public QuizQuestionsResponse quiz(UUID courseId, UUID quizId) {
    var quiz =
        courses.existsById(courseId)
            ? quizAccess.requirePublishedQuiz(quizId)
            : quizzes
                .findById(quizId)
                .orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found"));
    if (!courseId.equals(quiz.getSection().getOwnerId())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found in course");
    }
    if (quiz.getSection().getCourse() != null) {
      curriculumAccess.requireSectionAccess(
          quiz.getSection(), enrollment(courseId), Instant.now(), "Quiz");
    }
    return questions.preview(quiz);
  }

  private com.gii.common.entity.course.Lesson previewLesson(UUID courseId, UUID lessonId) {
    var lesson =
        courses.existsById(courseId)
            ? lessonAccess.requirePublishedLesson(lessonId)
            : lessons
                .findById(lessonId)
                .orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found"));
    if (!courseId.equals(lesson.getSection().getOwnerId())) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found in course");
    }
    return lesson;
  }

  private Enrollment enrollment(UUID courseId) {
    var course =
        courses
            .findById(courseId)
            .orElseGet(() -> {
              var t =
                  templates
                      .findById(courseId)
                      .orElseThrow(() ->
                          new ResponseStatusException(
                              HttpStatus.NOT_FOUND, "Course blueprint or offering not found"));
              var projection =
                  com.gii.common.entity.course.Course.builder()
                      .id(t.getId())
                      .template(t)
                      .slug(t.getSlug())
                      .studyMode(t.getStudyMode())
                      .build();
              projection.initializeFromBlueprint();
              return projection;
            });
    return Enrollment.builder().course(course).enrolledAt(Instant.now()).build();
  }
}
