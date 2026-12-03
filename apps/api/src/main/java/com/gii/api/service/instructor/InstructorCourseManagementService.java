package com.gii.api.service.instructor;

import com.gii.api.mapper.CourseAnnouncementMapper;
import com.gii.api.model.response.CourseAnnouncementResponse;
import com.gii.api.model.response.PageResponse;
import com.gii.api.model.response.instructor.InstructorCourseStudentResponse;
import com.gii.api.service.progress.CourseCompletionService;
import com.gii.common.repository.course.CourseAnnouncementRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InstructorCourseManagementService {
  private final EnrollmentRepository enrollments;
  private final CourseCompletionService completion;
  private final CourseAnnouncementRepository announcements;
  private final CourseAnnouncementMapper mapper;

  public PageResponse<InstructorCourseStudentResponse> students(UUID courseId, int page) {
    var result =
        enrollments.findByCourseId(
            courseId,
            PageRequest.of(
                Math.max(page, 0), 25, Sort.by("enrolledAt").descending().and(Sort.by("id"))));
    return new PageResponse<>(
        result.getContent().stream()
            .map(e ->
                new InstructorCourseStudentResponse(
                    e.getUser().getId(),
                    e.getUser().getFullName(),
                    e.getStatus(),
                    e.getEnrolledAt(),
                    e.getCompletedAt(),
                    completion.get(e.getUser().getId(), courseId)))
            .toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  public PageResponse<CourseAnnouncementResponse> announcements(UUID courseId, int page) {
    var result =
        announcements.findByCourseId(
            courseId,
            PageRequest.of(
                Math.max(page, 0), 25, Sort.by("createdAt").descending().and(Sort.by("id"))));
    return new PageResponse<>(
        result.getContent().stream().map(mapper::toResponse).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }
}
