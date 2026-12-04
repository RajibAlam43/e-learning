package com.gii.common.repository.content;

import com.gii.common.entity.content.BlogPost;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlogPostRepository extends JpaRepository<BlogPost, UUID> {
  Page<BlogPost> findByStatus(String status, Pageable pageable);

  Page<BlogPost> findByAuthorIdAndStatus(UUID id, String status, Pageable pageable);

  Page<BlogPost> findByAuthorId(UUID id, Pageable pageable);

  Optional<BlogPost> findBySlugAndStatus(String slug, String status);

  boolean existsBySlugAndIdNot(String slug, UUID id);

  boolean existsBySlug(String slug);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from BlogPost p where p.id=:id")
  Optional<BlogPost> findForUpdate(@Param("id") UUID id);
}
