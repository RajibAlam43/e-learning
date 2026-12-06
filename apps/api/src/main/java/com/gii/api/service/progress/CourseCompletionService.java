package com.gii.api.service.progress;

import com.gii.common.enums.LiveClassStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.course.LessonRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.enrollment.LessonProgressRepository;
import com.gii.common.repository.live.LiveClassAttendanceRepository;
import com.gii.common.repository.live.LiveClassRepository;
import com.gii.common.repository.live.LiveClassSlotRepository;
import com.gii.common.repository.quiz.QuizAttemptRepository;
import com.gii.common.repository.quiz.QuizRepository;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseCompletionService {

  private static final List<LiveClassStatus> COMPLETABLE_LIVE_CLASS_STATUSES =
      List.of(LiveClassStatus.SCHEDULED, LiveClassStatus.LIVE, LiveClassStatus.COMPLETED);

  private final LessonRepository lessonRepository;
  private final LessonProgressRepository lessonProgressRepository;
  private final QuizRepository quizRepository;
  private final QuizAttemptRepository quizAttemptRepository;
  private final LiveClassRepository liveClassRepository;
  private final LiveClassSlotRepository liveClassSlotRepository;
  private final LiveClassAttendanceRepository liveClassAttendanceRepository;
  private final EnrollmentRepository enrollmentRepository;

  public Map<UUID, CourseCompletion> getByCourseIds(UUID userId, List<UUID> courseIds) {
    if (courseIds.isEmpty()) {
      return Map.of();
    }
    Set<UUID> completedCourseIds =
        new HashSet<>(enrollmentRepository.findCompletedCourseIds(userId, courseIds));
    Map<UUID, Integer> totalLessons =
        toCountMap(
            lessonRepository.countCompletableByCourseIdsAndStatus(
                courseIds, PublishStatus.PUBLISHED));
    Map<UUID, Integer> completedLessons =
        toCountMap(
            lessonProgressRepository.countCompletedPublishedByUserIdAndCourseIds(
                userId, courseIds, PublishStatus.PUBLISHED));
    Map<UUID, Integer> totalQuizzes =
        toCountMap(quizRepository.countByCourseIdsAndStatus(courseIds, PublishStatus.PUBLISHED));
    Map<UUID, Integer> completedQuizzes =
        toCountMap(
            quizAttemptRepository.countCompletedQuizzesByUserIdAndCourseIds(
                userId, courseIds, PublishStatus.PUBLISHED));
    Map<UUID, Integer> totalLiveClasses =
        toCountMap(
            liveClassSlotRepository.countMandatoryByCourseIdsAndSectionStatus(
                courseIds,
                PublishStatus.PUBLISHED,
                List.of(LiveClassStatus.CANCELLED, LiveClassStatus.FAILED)));
    Map<UUID, Integer> completedLiveClasses =
        toCountMap(
            liveClassRepository.countByCourseIdsAndSectionStatusAndLiveClassStatus(
                courseIds, PublishStatus.PUBLISHED, LiveClassStatus.COMPLETED));

    Map<UUID, CourseCompletion> result = new HashMap<>();
    for (UUID courseId : courseIds) {
      int lessons = totalLessons.getOrDefault(courseId, 0);
      int completedLessonCount = completedLessons.getOrDefault(courseId, 0);
      int quizzes = totalQuizzes.getOrDefault(courseId, 0);
      int completedQuizCount = completedQuizzes.getOrDefault(courseId, 0);
      int liveClasses = totalLiveClasses.getOrDefault(courseId, 0);
      int completedLiveClassCount = completedLiveClasses.getOrDefault(courseId, 0);
      result.put(
          courseId,
          CourseCompletion.create(
              lessons,
              completedLessonCount,
              quizzes,
              completedQuizCount,
              liveClasses,
              completedLiveClassCount,
              completedCourseIds.contains(courseId)));
    }
    return result;
  }

  public CourseCompletion get(UUID userId, UUID courseId) {
    return getByCourseIds(userId, List.of(courseId)).get(courseId);
  }

  public Set<UUID> getCompletedQuizIds(UUID userId, UUID courseId) {
    return quizAttemptRepository
        .findCompletedQuizIds(userId, courseId, PublishStatus.PUBLISHED)
        .stream()
        .collect(Collectors.toUnmodifiableSet());
  }

  public Set<UUID> getAttendedLiveClassIds(UUID userId, UUID courseId) {
    return liveClassAttendanceRepository
        .findAttendedCompletableLiveClassIds(
            userId, courseId, PublishStatus.PUBLISHED, COMPLETABLE_LIVE_CLASS_STATUSES)
        .stream()
        .collect(Collectors.toUnmodifiableSet());
  }

  private Map<UUID, Integer> toCountMap(List<Object[]> rows) {
    Map<UUID, Integer> result = new HashMap<>();
    for (Object[] row : rows) {
      result.put((UUID) row[0], ((Number) row[1]).intValue());
    }
    return result;
  }

  public record CourseCompletion(
      int totalLessons,
      int completedLessons,
      int totalQuizzes,
      int completedQuizzes,
      int totalLiveClasses,
      int completedLiveClasses,
      int totalItems,
      int completedItems,
      double completionPercentage,
      boolean permanentlyCompleted) {

    static CourseCompletion create(
        int totalLessons,
        int completedLessons,
        int totalQuizzes,
        int completedQuizzes,
        int totalLiveClasses,
        int completedLiveClasses,
        boolean permanentlyCompleted) {
      int totalItems = totalLessons + totalQuizzes + totalLiveClasses;
      int completedItems = completedLessons + completedQuizzes + completedLiveClasses;
      // Completion is sticky: once an enrollment's completedAt is set, later curriculum changes
      // (new/removed lessons and quizzes) must never recompute this learner's percentage below
      // 100%, even if that leaves the current item counts at 0/0. The counts themselves stay
      // factual — only the percentage is pinned.
      double percentage =
          permanentlyCompleted
              ? 100.0
              : totalItems == 0 ? 0.0 : Math.round(completedItems * 10000.0 / totalItems) / 100.0;
      return new CourseCompletion(
          totalLessons,
          completedLessons,
          totalQuizzes,
          completedQuizzes,
          totalLiveClasses,
          completedLiveClasses,
          totalItems,
          completedItems,
          percentage,
          permanentlyCompleted);
    }
  }
}
