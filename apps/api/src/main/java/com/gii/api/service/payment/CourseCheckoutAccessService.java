package com.gii.api.service.payment;

import com.gii.common.entity.course.Course;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CourseCheckoutAccessService {
  private final EnrollmentRepository enrollments;

  public String error(UUID userId, Course course) {
    return enrollments
        .findByUserIdAndCourseIdAndStatus(userId, course.getId(), EnrollmentStatus.ACTIVE)
        .filter(e -> e.getExpiresAt() == null || e.getExpiresAt().isAfter(Instant.now()))
        .map(e ->
            e.getSourceCollection() == null
                ? "You already have access to this course. Open My Courses."
                : "This course is included in your active program. Open My Courses.")
        .orElse(null);
  }
}
