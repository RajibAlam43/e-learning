package com.gii.common.repository.course;

import com.gii.common.entity.course.Lesson;
import com.gii.common.enums.PublishStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonRepository extends JpaRepository<Lesson, UUID> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT l FROM Lesson l WHERE l.id = :id")
  Optional<Lesson> findByIdForUpdate(@Param("id") UUID id);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("DELETE FROM Lesson l WHERE l.section.id = :sectionId")
  void deleteCurriculumForSection(@Param("sectionId") UUID sectionId);

  @Query(
      """
        SELECT l FROM Lesson l, SectionItem si
        WHERE l.section.course.id = (
          SELECT c.id FROM Course c WHERE c.id = :courseId
        )
        AND si.section.id = l.section.id
        AND si.itemType = com.gii.common.enums.SectionItemType.LESSON
        AND si.itemId = l.id
        ORDER BY si.position ASC
      """)
  List<Lesson> findByCourseIdOrderByPositionAsc(@Param("courseId") UUID courseId);

  @Query(
      """
        SELECT l FROM Lesson l, SectionItem si
        WHERE l.section.id = :sectionId
        AND si.section.id = l.section.id
        AND si.itemType = com.gii.common.enums.SectionItemType.LESSON
        AND si.itemId = l.id
        ORDER BY si.position ASC
      """)
  List<Lesson> findBySectionIdOrderByPositionAsc(@Param("sectionId") UUID sectionId);

  @Query(
      """
        SELECT l FROM Lesson l, SectionItem si
        LEFT JOIN FETCH l.primaryMediaAsset
        WHERE l.section.course.id = (
          SELECT c.id FROM Course c WHERE c.id = :courseId
        )
        AND l.status = :status
        AND si.section.id = l.section.id
        AND si.itemType = com.gii.common.enums.SectionItemType.LESSON
        AND si.itemId = l.id
        ORDER BY l.section.position ASC, si.position ASC
      """)
  List<Lesson> findByCourseIdAndStatusWithMediaOrderByPositionAsc(
      @Param("courseId") UUID courseId, @Param("status") PublishStatus status);

  @Query(
      """
        SELECT COUNT(l) FROM Lesson l
        WHERE l.section.course.id = (
          SELECT c.id FROM Course c WHERE c.id = :courseId
        )
        AND l.status = :status
      """)
  long countByCourseIdAndStatus(
      @Param("courseId") UUID courseId, @Param("status") PublishStatus status);

  @Query(
      """
        SELECT c.id, COUNT(l)
        FROM Course c, Lesson l
        WHERE c.id IN :courseIds
        AND l.section.course.id = c.id
        AND l.status = :status
        GROUP BY c.id
      """)
  List<Object[]> countByCourseIdsAndStatus(
      @Param("courseIds") List<UUID> courseIds, @Param("status") PublishStatus status);

  @Query(
      """
        SELECT c.id, COUNT(l)
        FROM Course c, Lesson l
        WHERE c.id IN :courseIds
        AND l.section.course.id = c.id
        AND l.status = :status
        AND l.section.status = :status
        AND l.isMandatory = true
        AND l.section.isMandatory = true
        GROUP BY c.id
      """)
  List<Object[]> countCompletableByCourseIdsAndStatus(
      @Param("courseIds") List<UUID> courseIds, @Param("status") PublishStatus status);
}
