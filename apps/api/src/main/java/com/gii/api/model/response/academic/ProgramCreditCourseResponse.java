package com.gii.api.model.response.academic;

import com.gii.common.enums.AcademicAchievementSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProgramCreditCourseResponse(
    UUID courseTemplateId,
    String title,
    boolean mandatory,
    BigDecimal expectedCredits,
    BigDecimal awardedCredits,
    BigDecimal countedCredits,
    AcademicAchievementSource source,
    Instant achievedAt) {}
