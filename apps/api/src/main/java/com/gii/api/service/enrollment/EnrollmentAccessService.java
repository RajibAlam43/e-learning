package com.gii.api.service.enrollment;

import com.gii.api.exception.ForbiddenApiException;
import com.gii.common.entity.course.Lesson;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.repository.course.LessonRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class EnrollmentAccessService {

  private final LessonRepository lessonRepository;
  private final EnrollmentRepository enrollmentRepository;

  public void verifyCanAccessLesson(UUID userId, UUID lessonId) {
    Lesson lesson =
        lessonRepository
            .findById(lessonId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found"));

    if (lesson.getSection().getCourse() == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lesson not found");
    }

    if (lesson.getIsFree()) {
      return;
    }

    boolean hasAccess =
        enrollmentRepository
            .findByUserIdAndContentCourseIdAndStatus(
                userId, lesson.getSection().getCourse().getId(), EnrollmentStatus.ACTIVE)
            .stream()
            .anyMatch(
                e -> e.getExpiresAt() == null || e.getExpiresAt().isAfter(java.time.Instant.now()));

    if (!hasAccess) {
      throw new ForbiddenApiException("You do not have access to this lesson");
    }
  }
}
