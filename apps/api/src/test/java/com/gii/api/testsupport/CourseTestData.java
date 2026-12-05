package com.gii.api.testsupport;

import com.gii.common.entity.course.Course;
import com.gii.common.entity.course.CourseTemplate;
import com.gii.common.entity.user.User;
import com.gii.common.enums.CourseLanguage;
import com.gii.common.enums.CourseLevel;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import java.math.BigDecimal;

public final class CourseTestData {

  private static final java.util.concurrent.atomic.AtomicInteger TIMETABLE_SEQUENCE =
      new java.util.concurrent.atomic.AtomicInteger();

  private CourseTestData() {}

  public static Course course(String title, String slug, User creator) {
    // Ordinary fixtures represent enrollable cohorts. Give each a distinct class minute;
    // conflict/missing-timetable tests explicitly supply the teaching times they exercise.
    int slot = Math.floorMod(TIMETABLE_SEQUENCE.getAndIncrement(), 7 * 1439);
    var start = java.time.LocalTime.MIDNIGHT.plusMinutes(slot % 1439);
    CourseTemplate template =
        CourseTemplate.builder()
            .title(title)
            .level(CourseLevel.BEGINNER)
            .language(CourseLanguage.EN)
            .liveSessionCount(0)
            .quizCount(0)
            .recordedHoursCount(0)
            .build();
    Course offering =
        Course.builder()
            .template(template)
            .name(title)
            .slug(slug)
            .priceBdt(BigDecimal.ZERO)
            .studyMode(StudyMode.COHORT_BASED)
            .timezone("UTC")
            .weeklyTimetable(
                java.util.List.of(
                    new com.gii.common.dto.course.WeeklyClassTime(
                        java.time.DayOfWeek.of(slot / 1439 + 1).name(),
                        start.toString(),
                        start.plusMinutes(1).toString())))
            .status(PublishStatus.DRAFT)
            .isFree(false)
            .createdBy(creator)
            .build();
    offering.initializeFromBlueprint();
    return offering;
  }
}
