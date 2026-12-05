package com.gii.api.model.response.academic;

import com.gii.common.dto.course.WeeklyClassTime;
import com.gii.common.enums.CourseLanguage;
import com.gii.common.enums.CourseLevel;
import com.gii.common.enums.StudyMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EnrollmentCatalogueResponse(List<Program> programs, List<CourseChoice> courses) {
  public record Program(UUID id, String title, List<String> semesters) {}

  public record Membership(UUID programId, String semester) {}

  public record Offering(
      UUID courseId,
      UUID courseTemplateId,
      String title,
      String slug,
      BigDecimal priceBdt,
      UUID semesterId,
      String semesterName,
      String timezone,
      Instant startsAt,
      Instant endsAt,
      List<WeeklyClassTime> weeklyTimetable,
      List<com.gii.common.service.payment.CourseTimetableService.Period> classTimes,
      List<String> instructorNames,
      boolean available,
      String unavailableReason,
      boolean enrolled,
      com.gii.common.service.payment.CourseCoverageService.Coverage coverage) {
    public Offering(
        UUID courseId,
        UUID courseTemplateId,
        String title,
        String slug,
        BigDecimal priceBdt,
        UUID semesterId,
        String semesterName,
        String timezone,
        Instant startsAt,
        Instant endsAt,
        List<WeeklyClassTime> weeklyTimetable,
        List<com.gii.common.service.payment.CourseTimetableService.Period> classTimes,
        List<String> instructorNames,
        boolean available,
        String unavailableReason,
        boolean enrolled) {
      this(
          courseId,
          courseTemplateId,
          title,
          slug,
          priceBdt,
          semesterId,
          semesterName,
          timezone,
          startsAt,
          endsAt,
          weeklyTimetable,
          classTimes,
          instructorNames,
          available,
          unavailableReason,
          enrolled,
          null);
    }
  }

  public record CourseChoice(
      UUID courseTemplateId,
      String title,
      String thumbnailUrl,
      BigDecimal credits,
      StudyMode studyMode,
      CourseLevel level,
      CourseLanguage language,
      List<String> categories,
      List<Membership> memberships,
      List<Offering> offerings,
      List<MissingPrerequisite> missingPrerequisites) {}

  public record MissingPrerequisite(UUID courseTemplateId, String title) {}
}
