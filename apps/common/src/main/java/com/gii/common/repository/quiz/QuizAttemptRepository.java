package com.gii.common.repository.quiz;

import com.gii.common.entity.quiz.QuizAttempt;
import com.gii.common.enums.PublishStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, UUID> {

  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT a FROM QuizAttempt a WHERE a.id = :id")
  Optional<QuizAttempt> findByIdForUpdate(@Param("id") UUID id);

  List<QuizAttempt> findByQuizIdAndEnrollmentIdOrderByAttemptNoDesc(UUID quizId, UUID enrollmentId);

  Optional<QuizAttempt> findByIdAndUserId(UUID id, UUID userId);

  long countByQuizIdAndEnrollmentId(UUID quizId, UUID enrollmentId);

  boolean existsByQuizId(UUID quizId);

  @Query("SELECT count(a) > 0 FROM QuizAttempt a WHERE a.quiz.section.id = :sectionId")
  boolean existsForSection(@Param("sectionId") UUID sectionId);

  @Query(
      """
        SELECT qa.enrollment.course.id, COUNT(DISTINCT qa.quiz.id)
        FROM QuizAttempt qa
        WHERE qa.user.id = :userId
        AND qa.enrollment.course.id IN :courseIds
        AND qa.quiz.status = :status
        AND qa.quiz.section.status = :status
        AND qa.quiz.section.isMandatory = true
        AND qa.submittedAt IS NOT NULL
        AND (qa.passed = true OR qa.attemptNo >= qa.quiz.maxAttempts)
        GROUP BY qa.enrollment.course.id
      """)
  List<Object[]> countCompletedQuizzesByUserIdAndCourseIds(
      @Param("userId") UUID userId,
      @Param("courseIds") List<UUID> courseIds,
      @Param("status") PublishStatus status);

  @Query(
      """
        SELECT DISTINCT qa.quiz.id
        FROM QuizAttempt qa
        WHERE qa.user.id = :userId
        AND qa.enrollment.course.id = :courseId
        AND qa.quiz.status = :status
        AND qa.quiz.section.status = :status
        AND qa.submittedAt IS NOT NULL
        AND (qa.passed = true OR qa.attemptNo >= qa.quiz.maxAttempts)
      """)
  List<UUID> findCompletedQuizIds(
      @Param("userId") UUID userId,
      @Param("courseId") UUID courseId,
      @Param("status") PublishStatus status);
}
