package com.gii.api.service.course;

import com.gii.api.model.request.admin.CreateThumbnailUploadRequest;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.common.entity.course.Course;
import com.gii.common.repository.course.CourseInstructorRepository;
import com.gii.common.repository.course.CourseSectionRepository;
import com.gii.common.repository.course.LessonRepository;
import com.gii.common.repository.course.LessonResourceRepository;
import com.gii.common.repository.course.MediaAssetRepository;
import com.gii.common.repository.quiz.QuizRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Assignment-scoped authorization shared by the existing curriculum management endpoints. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseContentAccessService {
  private final CurrentUserService currentUser;
  private final CourseInstructorRepository assignments;
  private final CourseSectionRepository sections;
  private final LessonRepository lessons;
  private final QuizRepository quizzes;
  private final LessonResourceRepository resources;
  private final MediaAssetRepository media;
  private final com.gii.common.repository.live.LiveClassRepository liveClasses;

  public boolean admin(Authentication auth) {
    return role(auth, "ROLE_ADMIN") || role(auth, "ROLE_SUPER_ADMIN");
  }

  private boolean role(Authentication auth, String role) {
    return auth != null
        && auth.isAuthenticated()
        && auth.getAuthorities().stream().anyMatch(a -> role.equals(a.getAuthority()));
  }

  public boolean course(UUID id, Authentication auth) {
    return admin(auth)
        || (role(auth, "ROLE_INSTRUCTOR")
            && id != null
            && assignments.existsByCourseIdAndInstructorId(id, currentUser.getCurrentUserId(auth)));
  }

  private boolean offering(Course course, Authentication auth) {
    return course != null && course(course.getId(), auth);
  }

  public boolean section(UUID id, Authentication auth) {
    return admin(auth)
        || sections.findById(id).map(s -> offering(s.getCourse(), auth)).orElse(false);
  }

  public boolean liveClass(UUID id, Authentication auth) {
    return admin(auth)
        || liveClasses.findById(id).map(live -> offering(live.getCourse(), auth)).orElse(false);
  }

  public boolean lesson(UUID id, Authentication auth) {
    return admin(auth)
        || lessons.findById(id).map(l -> offering(l.getSection().getCourse(), auth)).orElse(false);
  }

  public boolean quiz(UUID id, Authentication auth) {
    return admin(auth)
        || quizzes.findById(id).map(q -> offering(q.getSection().getCourse(), auth)).orElse(false);
  }

  public boolean resource(UUID id, Authentication auth) {
    return admin(auth)
        || resources.findById(id).map(r -> lesson(r.getLesson().getId(), auth)).orElse(false);
  }

  public boolean media(UUID id, Authentication auth) {
    return admin(auth)
        || media.findById(id).map(m -> lesson(m.getLesson().getId(), auth)).orElse(false);
  }

  public boolean thumbnail(CreateThumbnailUploadRequest request, Authentication auth) {
    return admin(auth)
        || (role(auth, "ROLE_INSTRUCTOR")
            && request.ownerType().name().equals("COURSE")
            && !assignments.findByInstructorId(currentUser.getCurrentUserId(auth)).isEmpty());
  }
}
