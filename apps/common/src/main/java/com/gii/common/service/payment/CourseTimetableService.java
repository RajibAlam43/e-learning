package com.gii.common.service.payment;

import com.gii.common.dto.course.WeeklyClassTime;
import com.gii.common.entity.course.Course;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.LiveClassStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.live.LiveClassRepository;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Shared by checkout, semester/program registration and payment activation. */
@Service
@RequiredArgsConstructor
public class CourseTimetableService {
  private final EnrollmentRepository enrollments;
  private final LiveClassRepository liveClasses;

  public record Period(Instant startsAt, Instant endsAt) {}

  public record Warning(
      UUID studentId, String studentName, UUID otherCourseId, String otherCourseTitle) {}

  public void validateTimetable(String timezone, List<WeeklyClassTime> slots) {
    try {
      ZoneId.of(timezone);
      if (slots == null || slots.size() > 28) {
        throw new IllegalArgumentException();
      }
      for (var slot : slots) {
        DayOfWeek.valueOf(slot.dayOfWeek());
        if (!LocalTime.parse(slot.startsAt()).isBefore(LocalTime.parse(slot.endsAt()))) {
          throw new IllegalArgumentException();
        }
      }
      for (int i = 0; i < slots.size(); i++) {
        for (int j = i + 1; j < slots.size(); j++) {
          var a = slots.get(i);
          var b = slots.get(j);
          if (a.dayOfWeek().equals(b.dayOfWeek())
              && LocalTime.parse(a.startsAt()).isBefore(LocalTime.parse(b.endsAt()))
              && LocalTime.parse(b.startsAt()).isBefore(LocalTime.parse(a.endsAt()))) {
            throw new IllegalArgumentException();
          }
        }
      }
    } catch (RuntimeException e) {
      throw new EnrollmentPolicyViolationException(
          "Use a valid timezone and non-overlapping class times with the end after the start");
    }
  }

  public boolean ready(Course course, Instant now) {
    if (course.getStudyMode() == StudyMode.SELF_PACED) {
      return true;
    }
    if (course.getWeeklyTimetable() != null && !course.getWeeklyTimetable().isEmpty()) {
      try {
        validateTimetable(course.getTimezone(), course.getWeeklyTimetable());
        return true;
      } catch (EnrollmentPolicyViolationException e) {
        return false;
      }
    }
    return !scheduled(course, now, now.plus(3660, ChronoUnit.DAYS)).isEmpty();
  }

  public void validateStudent(Course course, UUID userId, Instant now) {
    validateStudent(course, userId, now, Set.of());
  }

  public void validateStudent(Course course, UUID userId, Instant now, Set<UUID> ignoredCourseIds) {
    if (course.getStudyMode() == StudyMode.SELF_PACED) {
      return;
    }
    if (!ready(course, now)) {
      throw new EnrollmentPolicyViolationException(
          "Enrollment is unavailable until this course has a class timetable");
    }
    for (var enrollment : enrollments.findByUserIdAndStatus(userId, EnrollmentStatus.ACTIVE)) {
      if (ignoredCourseIds.contains(enrollment.getCourse().getId())
          || enrollment.getCourse().getId().equals(course.getId())
          || (enrollment.getExpiresAt() != null && !now.isBefore(enrollment.getExpiresAt()))) {
        continue;
      }
      if (overlaps(course, enrollment.getCourse(), now)) {
        throw new EnrollmentPolicyViolationException(
            "Class times conflict with your active course: " + enrollment.getCourse().getTitle());
      }
    }
  }

  public void validateSelection(List<Course> courses, Instant now) {
    for (int i = 0; i < courses.size(); i++) {
      if (!ready(courses.get(i), now)) {
        throw new EnrollmentPolicyViolationException(
            "Class timetable is not yet set: " + courses.get(i).getTitle());
      }
      for (int j = i + 1; j < courses.size(); j++) {
        if (!java.util.Objects.equals(courses.get(i).getId(), courses.get(j).getId())
            && overlaps(courses.get(i), courses.get(j), now)) {
          throw new EnrollmentPolicyViolationException(
              "Class times conflict: "
                  + courses.get(i).getTitle()
                  + " / "
                  + courses.get(j).getTitle());
        }
      }
    }
  }

  public boolean overlaps(Course a, Course b, Instant now) {
    if (a.getStudyMode() == StudyMode.SELF_PACED || b.getStudyMode() == StudyMode.SELF_PACED) {
      return false;
    }
    Instant from = now;
    if (a.getStartsAt() != null && a.getStartsAt().isAfter(from)) {
      from = a.getStartsAt();
    }
    if (b.getStartsAt() != null && b.getStartsAt().isAfter(from)) {
      from = b.getStartsAt();
    }
    Instant until = from.plus(400, ChronoUnit.DAYS);
    if (a.getEndsAt() != null) {
      until = a.getEndsAt();
    }
    if (b.getEndsAt() != null && b.getEndsAt().isBefore(until)) {
      until = b.getEndsAt();
    }
    if (!from.isBefore(until)) {
      return false;
    }
    var left = periods(a, from, until);
    var right = periods(b, from, until);
    int i = 0;
    int j = 0;
    while (i < left.size() && j < right.size()) {
      var x = left.get(i);
      var y = right.get(j);
      if (x.startsAt().isBefore(y.endsAt()) && y.startsAt().isBefore(x.endsAt())) {
        return true;
      }
      if (!x.endsAt().isAfter(y.endsAt())) {
        i++;
      } else {
        j++;
      }
    }
    return false;
  }

  public List<Period> periods(Course course, Instant from, Instant until) {
    if (course.getStudyMode() == StudyMode.SELF_PACED) {
      return List.of();
    }
    var result = new ArrayList<>(scheduled(course, from, until));
    if (course.getWeeklyTimetable() != null && !course.getWeeklyTimetable().isEmpty()) {
      try {
        validateTimetable(course.getTimezone(), course.getWeeklyTimetable());
        var zone = ZoneId.of(course.getTimezone());
        var first = from.atZone(zone).toLocalDate();
        var last = until.atZone(zone).toLocalDate();
        for (var slot : course.getWeeklyTimetable()) {
          var day = DayOfWeek.valueOf(slot.dayOfWeek());
          var date =
              first.plusDays(Math.floorMod(day.getValue() - first.getDayOfWeek().getValue(), 7));
          while (!date.isAfter(last)) {
            var start = date.atTime(LocalTime.parse(slot.startsAt())).atZone(zone).toInstant();
            var end = date.atTime(LocalTime.parse(slot.endsAt())).atZone(zone).toInstant();
            if (start.isBefore(end) && end.isAfter(from) && start.isBefore(until)) {
              result.add(new Period(start, end));
            }
            date = date.plusWeeks(1);
          }
        }
      } catch (EnrollmentPolicyViolationException e) {
        // An incomplete draft timetable does not invent teaching times.
      }
    }
    return result.stream().distinct().sorted(Comparator.comparing(Period::startsAt)).toList();
  }

  private List<Period> scheduled(Course course, Instant from, Instant until) {
    if (course.getId() == null) {
      return List.of();
    }
    return liveClasses
        .findByCourseIdInAndStatusInOrderByStartsAtAsc(
            List.of(course.getId()), List.of(LiveClassStatus.SCHEDULED, LiveClassStatus.LIVE))
        .stream()
        .filter(l -> l.getEndsAt().isAfter(from) && l.getStartsAt().isBefore(until))
        .map(l -> new Period(l.getStartsAt(), l.getEndsAt()))
        .toList();
  }

  public List<Warning> warnings(Course course, Instant now) {
    var result = new LinkedHashSet<Warning>();
    for (var student :
        enrollments.findByCourseIdAndStatus(course.getId(), EnrollmentStatus.ACTIVE)) {
      if (student.getExpiresAt() != null && !now.isBefore(student.getExpiresAt())) {
        continue;
      }
      for (var peer :
          enrollments.findByUserIdAndStatus(student.getUser().getId(), EnrollmentStatus.ACTIVE)) {
        if (peer.getCourse().getId().equals(course.getId())
            || (peer.getExpiresAt() != null && !now.isBefore(peer.getExpiresAt()))) {
          continue;
        }
        if (overlaps(course, peer.getCourse(), now)) {
          result.add(
              new Warning(
                  student.getUser().getId(),
                  student.getUser().getFullName(),
                  peer.getCourse().getId(),
                  peer.getCourse().getTitle()));
        }
      }
    }
    return List.copyOf(result);
  }
}
