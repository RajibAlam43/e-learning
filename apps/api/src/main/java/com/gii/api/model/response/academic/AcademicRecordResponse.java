package com.gii.api.model.response.academic;

import com.gii.common.enums.AcademicAchievementSource;
import com.gii.common.enums.StudyMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AcademicRecordResponse(
    UUID userId, BigDecimal totalCredits, List<Achievement> achievements) {
  public record Achievement(
      UUID achievementId,
      UUID courseTemplateId,
      UUID courseId,
      UUID semesterId,
      String courseTitle,
      BigDecimal credits,
      AcademicAchievementSource source,
      Instant achievedAt,
      StudyMode studyMode) {}
}
