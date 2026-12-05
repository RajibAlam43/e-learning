package com.gii.common.repository.course;

import com.gii.common.entity.course.Category;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

  Optional<Category> findBySlug(String slug);

  boolean existsBySlug(String slug);

  boolean existsByParentId(UUID parentId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT c FROM Category c WHERE c.id = :categoryId")
  Optional<Category> findByIdForUpdate(@Param("categoryId") UUID categoryId);

  @Query(
      """
      SELECT COUNT(c) > 0 FROM Category c
      WHERE c.id = :categoryId AND (
        EXISTS (SELECT cc.id FROM CourseCategory cc WHERE cc.category = c)
        OR EXISTS (SELECT bc.id FROM BlueprintCategory bc WHERE bc.category = c)
      )
      """)
  boolean isUsedByCourse(@Param("categoryId") UUID categoryId);

  List<Category> findByParentIsNull();

  List<Category> findAllByOrderByNameAsc();
}
