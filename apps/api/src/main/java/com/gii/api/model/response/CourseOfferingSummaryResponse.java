package com.gii.api.model.response;

import com.gii.common.enums.StudyMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CourseOfferingSummaryResponse(
    UUID courseId,
    String title,
    String slug,
    BigDecimal priceBdt,
    StudyMode studyMode,
    String semesterName,
    Instant startsAt,
    Instant endsAt,
    String timezone,
    boolean enrollable,
    List<String> instructorNames,
    List<ClassTime> classTimes) {
  public record ClassTime(Instant startsAt, Instant endsAt) {}
}
