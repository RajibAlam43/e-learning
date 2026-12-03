package com.gii.api.model.response.instructor;

import com.gii.api.service.progress.CourseCompletionService.CourseCompletion;
import com.gii.common.enums.EnrollmentStatus;
import java.time.Instant;
import java.util.UUID;

public record InstructorCourseStudentResponse(
    UUID studentId,
    String name,
    EnrollmentStatus status,
    Instant enrolledAt,
    Instant completedAt,
    CourseCompletion progress) {}
