package com.gii.api.model.response;

import com.gii.api.model.response.academic.SemesterResponse;
import com.gii.common.enums.CourseLanguage;
import com.gii.common.enums.CourseLevel;
import com.gii.common.enums.StudyMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CourseDetailsResponse(
    UUID id,
    UUID courseTemplateId,
    String title,
    String slug,
    String thumbnailUrl,
    LessonVideoResponse video,
    String shortDescription,
    String description,
    List<String> highlights,
    BigDecimal priceBdt,
    List<String> courseOutcomes,
    List<String> requirements,
    List<String> prerequisites,
    List<CourseProgramRef> prerequisiteCourses,
    Boolean enrollable,
    CourseLevel level,
    CourseLanguage language,
    StudyMode studyMode,
    String timezone,
    List<com.gii.common.dto.course.WeeklyClassTime> weeklyTimetable,
    Instant enrollmentStartsAt,
    Instant enrollmentEndsAt,
    Instant startsAt,
    Instant endsAt,
    Integer capacity,
    Integer accessDurationDays,
    List<CategoryResponse> categories,
    List<CourseSectionResponse> sections,
    List<InstructorSummaryResponse> instructors,
    Instant publishedAt,
    Integer lessonCount,
    Integer videoCount,
    Integer liveSessionCount,
    Integer quizCount,
    Integer recordedHoursCount,
    Boolean isFree,
    Double averageRating,
    Long totalReviews,
    BigDecimal credits,
    SemesterResponse semester,
    List<CourseProgramRef> programs) {}
