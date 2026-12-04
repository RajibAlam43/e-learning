package com.gii.api.service.course;

import com.gii.api.controller.CourseTimetableApi.SaveTimetable;
import com.gii.api.controller.CourseTimetableApi.Timetable;
import com.gii.common.entity.course.Course;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.service.payment.CourseTimetableService;
import com.gii.common.service.payment.EnrollmentPolicyViolationException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class CourseTimetableManagementService {
  private final CourseRepository courses;
  private final CourseTimetableService timetable;

  @Transactional(readOnly = true)
  public Timetable get(UUID courseId) {
    return response(
        courses
            .findById(courseId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offering not found")));
  }

  public Timetable save(UUID courseId, SaveTimetable request) {
    var course =
        courses
            .findByIdForUpdate(courseId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offering not found"));
    if (course.getStudyMode() != StudyMode.COHORT_BASED) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Self-paced courses do not need a class timetable");
    }
    try {
      timetable.validateTimetable(request.timezone(), request.weeklyTimetable());
    } catch (EnrollmentPolicyViolationException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
    }
    course.setTimezone(request.timezone());
    course.setWeeklyTimetable(List.copyOf(request.weeklyTimetable()));
    courses.saveAndFlush(course);
    return response(course);
  }

  private Timetable response(Course course) {
    return new Timetable(
        course.getTimezone(),
        course.getStartsAt(),
        course.getEndsAt(),
        course.getWeeklyTimetable(),
        timetable.ready(course, Instant.now()),
        timetable.warnings(course, Instant.now()));
  }
}
