package com.gii.api.model.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CollectionCourseSummaryResponse(
    UUID id,
    com.gii.common.enums.StudyMode studyMode,
    String title,
    String slug,
    String thumbnailUrl,
    Integer position,
    Boolean isMandatory,
    UUID courseTemplateId,
    BigDecimal credits,
    Boolean available,
    Boolean enrollable,
    String termLabel,
    List<String> prerequisiteTitles,
    List<CourseProgramRef> prerequisiteCourses,
    String shortDescription,
    String description,
    Integer lessonCount,
    Integer videoCount,
    Integer quizCount,
    Integer liveSessionCount,
    Integer recordedHoursCount,
    List<CourseSectionResponse> sections,
    List<CourseOfferingSummaryResponse> offerings) {}
