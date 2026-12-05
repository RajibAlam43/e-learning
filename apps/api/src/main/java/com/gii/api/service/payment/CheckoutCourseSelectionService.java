package com.gii.api.service.payment;

import com.gii.common.entity.course.Course;
import com.gii.common.service.payment.CourseTimetableService;
import com.gii.common.service.payment.EnrollmentPolicyViolationException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** A checkout may purchase only one offering of each academic course definition. */
@Service
@RequiredArgsConstructor
public class CheckoutCourseSelectionService {
  private final CourseTimetableService timetable;

  public void validate(List<Course> courses) {
    Map<UUID, UUID> offeringByTemplate = new HashMap<>();
    for (Course course : courses) {
      UUID previous = offeringByTemplate.putIfAbsent(course.getTemplate().getId(), course.getId());
      if (previous != null && !previous.equals(course.getId())) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "Choose only one offering of the same course");
      }
    }
    try {
      timetable.validateSelection(courses, Instant.now());
    } catch (EnrollmentPolicyViolationException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
  }
}
