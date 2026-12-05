package com.gii.api.service.academic;

import com.gii.api.model.response.academic.AcademicRecordResponse;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.repository.academic.AcademicAchievementRepository;
import com.gii.common.repository.course.CourseRepository;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AcademicAchievementService {
  private final AcademicAchievementRepository achievements;
  private final CourseRepository courses;

  @Transactional
  public void awardCompletion(Enrollment enrollment) {
    if (enrollment.getCompletedAt() == null) {
      throw new IllegalArgumentException("Only completed enrollments can receive academic credits");
    }
    achievements.awardCompletion(enrollment.getId());
  }

  @Transactional(readOnly = true)
  public AcademicRecordResponse get(UUID userId) {
    var awards = achievements.findByUserIdOrderByAchievedAtDesc(userId);
    var offerings =
        courses
            .findAllById(
                awards.stream()
                    .map(item -> item.getSourceCourseId())
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList())
            .stream()
            .collect(java.util.stream.Collectors.toMap(course -> course.getId(), course -> course));
    var items =
        awards.stream()
            .map(item ->
                new AcademicRecordResponse.Achievement(
                    item.getId(),
                    item.getCourseTemplateId(),
                    item.getSourceCourseId(),
                    item.getSemesterId(),
                    item.getCourseTitle(),
                    item.getCredits(),
                    item.getSource(),
                    item.getAchievedAt(),
                    offerings.containsKey(item.getSourceCourseId())
                        ? offerings.get(item.getSourceCourseId()).getStudyMode()
                        : null))
            .toList();
    return new AcademicRecordResponse(
        userId,
        items.stream()
            .map(AcademicRecordResponse.Achievement::credits)
            .reduce(BigDecimal.ZERO, BigDecimal::add),
        items);
  }
}
