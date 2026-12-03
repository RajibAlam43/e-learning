package com.gii.api.model.response.admin;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CourseBlueprintResponse(
    UUID courseTemplateId,
    String title,
    String titleEn,
    String description,
    BigDecimal credits,
    Integer lessonCount,
    Integer videoCount,
    Integer quizCount,
    Integer liveSessionCount,
    Integer recordedHoursCount,
    List<AdminCourseSectionResponse> sections) {}
