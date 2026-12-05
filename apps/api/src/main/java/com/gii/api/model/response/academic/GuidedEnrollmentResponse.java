package com.gii.api.model.response.academic;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record GuidedEnrollmentResponse(
    UUID semesterId,
    UUID programId,
    String programTitle,
    BigDecimal creditLimit,
    BigDecimal usedCredits,
    BigDecimal assignedCredits,
    BigDecimal plannedCredits,
    BigDecimal remainingCredits,
    List<GuidedCourse> courses,
    List<SkippedCourse> skipped,
    boolean enrolled) {
  public record GuidedCourse(
      UUID courseId,
      UUID courseTemplateId,
      String title,
      String slug,
      BigDecimal credits,
      int curriculumSemester,
      String timezone,
      List<com.gii.common.dto.course.WeeklyClassTime> weeklyTimetable,
      List<GuidedOffering> offerings) {}

  public record GuidedOffering(
      UUID courseId,
      String timezone,
      List<com.gii.common.dto.course.WeeklyClassTime> weeklyTimetable) {}

  public record SkippedCourse(
      UUID courseTemplateId, String title, int curriculumSemester, String reason) {}
}
