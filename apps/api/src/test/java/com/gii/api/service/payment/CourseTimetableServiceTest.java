package com.gii.api.service.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.gii.common.dto.course.WeeklyClassTime;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.entity.live.LiveClass;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.live.LiveClassRepository;
import com.gii.common.service.payment.CourseTimetableService;
import com.gii.common.service.payment.EnrollmentPolicyViolationException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CourseTimetableServiceTest {
  private final EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
  private final LiveClassRepository liveClasses = mock(LiveClassRepository.class);
  private final CourseTimetableService service =
      new CourseTimetableService(enrollments, liveClasses);
  private static final Instant NOW = Instant.parse("2030-01-07T00:00:00Z");

  @Test
  void overlapsActualIntervalsButAllowsAdjacentClasses() {
    var a = course("Asia/Dhaka", "09:00", "10:00");
    var b = course("Asia/Dhaka", "09:30", "10:30");
    var adjacent = course("Asia/Dhaka", "10:00", "11:00");
    assertThat(service.overlaps(a, b, NOW)).isTrue();
    assertThat(service.overlaps(a, adjacent, NOW)).isFalse();
    assertThatThrownBy(() -> service.validateSelection(List.of(a, b), NOW))
        .isInstanceOf(EnrollmentPolicyViolationException.class)
        .hasMessageContaining("conflict");
  }

  @Test
  void repeatedOfferingInOverlappingCollectionsIsOneClass() {
    var course = course("UTC", "09:00", "10:00");
    service.validateSelection(List.of(course, course), NOW);
  }

  @Test
  void comparesTimezonesAndIgnoresNonOverlappingTeachingDateRanges() {
    var dhaka = course("Asia/Dhaka", "13:00", "14:00");
    var tokyo = course("Asia/Tokyo", "16:00", "17:00");
    assertThat(service.overlaps(dhaka, tokyo, NOW)).isTrue();
    dhaka.setEndsAt(Instant.parse("2030-02-01T00:00:00Z"));
    tokyo.setStartsAt(Instant.parse("2030-02-01T00:00:00Z"));
    assertThat(service.overlaps(dhaka, tokyo, NOW)).isFalse();
  }

  @Test
  void noTimetableBlocksOnlyThatCohortAndNeverSelfPaced() {
    var missing = Course.builder().id(UUID.randomUUID()).title("Unscheduled").build();
    assertThat(service.ready(missing, NOW)).isFalse();
    assertThatThrownBy(() -> service.validateStudent(missing, UUID.randomUUID(), NOW))
        .isInstanceOf(EnrollmentPolicyViolationException.class)
        .hasMessageContaining("timetable");
    missing.setStudyMode(StudyMode.SELF_PACED);
    assertThat(service.ready(missing, NOW)).isTrue();
    assertThat(service.overlaps(missing, course("UTC", "09:00", "10:00"), NOW)).isFalse();
  }

  @Test
  void expiredAccessDoesNotBlockButActiveAccessDoesAndReplacementCanIgnoreOldBatch() {
    UUID student = UUID.randomUUID();
    var existing = course("UTC", "09:00", "10:00");
    var target = course("UTC", "09:30", "10:30");
    var enrollment =
        Enrollment.builder()
            .course(existing)
            .status(EnrollmentStatus.ACTIVE)
            .expiresAt(NOW.minusSeconds(1))
            .build();
    when(enrollments.findByUserIdAndStatus(student, EnrollmentStatus.ACTIVE))
        .thenReturn(List.of(enrollment));
    service.validateStudent(target, student, NOW);
    enrollment.setExpiresAt(null);
    assertThatThrownBy(() -> service.validateStudent(target, student, NOW))
        .hasMessageContaining("active course");
    service.validateStudent(target, student, NOW, Set.of(existing.getId()));
  }

  @Test
  void scheduledClassesAlsoConflictWithWeeklyTimetables() {
    var weekly = course("UTC", "09:00", "10:00");
    var scheduled = Course.builder().id(UUID.randomUUID()).title("Scheduled").build();
    var live =
        LiveClass.builder()
            .startsAt(Instant.parse("2030-01-07T09:30:00Z"))
            .endsAt(Instant.parse("2030-01-07T10:30:00Z"))
            .build();
    when(liveClasses.findByCourseIdInAndStatusInOrderByStartsAtAsc(any(), any()))
        .thenAnswer(call ->
            ((List<?>) call.getArgument(0)).contains(scheduled.getId())
                ? List.of(live)
                : List.of());
    assertThat(service.ready(scheduled, NOW)).isTrue();
    assertThat(service.overlaps(weekly, scheduled, NOW)).isTrue();
  }

  @Test
  void rejectsOverlappingInvalidOrOvernightSlots() {
    for (var slots :
        List.of(
            List.of(new WeeklyClassTime("MONDAY", "10:00", "09:00")),
            List.of(
                new WeeklyClassTime("MONDAY", "09:00", "10:00"),
                new WeeklyClassTime("MONDAY", "09:30", "10:30")),
            List.of(new WeeklyClassTime("INVALID", "09:00", "10:00")))) {
      assertThatThrownBy(() -> service.validateTimetable("Asia/Dhaka", slots))
          .isInstanceOf(EnrollmentPolicyViolationException.class);
    }
    assertThatThrownBy(() -> service.validateTimetable("Invalid/Zone", List.of()))
        .isInstanceOf(EnrollmentPolicyViolationException.class);
  }

  private Course course(String timezone, String start, String end) {
    return Course.builder()
        .id(UUID.randomUUID())
        .title("Course")
        .timezone(timezone)
        .startsAt(NOW)
        .endsAt(NOW.plusSeconds(86400L * 90))
        .weeklyTimetable(List.of(new WeeklyClassTime("MONDAY", start, end)))
        .build();
  }
}
