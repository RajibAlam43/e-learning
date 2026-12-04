package com.gii.api.model.response.academic;

import com.gii.api.model.response.CourseOfferingSummaryResponse;
import com.gii.common.enums.StudyMode;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SemesterCourseResponse(
    UUID courseId,
    UUID courseTemplateId,
    String title,
    String slug,
    String thumbnailUrl,
    StudyMode studyMode,
    BigDecimal credits,
    String timezone,
    List<String> instructorNames,
    List<CourseOfferingSummaryResponse.ClassTime> classTimes,
    boolean selected,
    boolean available,
    String unavailableReason) {}
