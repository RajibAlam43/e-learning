package com.gii.common.repository.course;

import com.gii.common.entity.course.BlueprintCategory;
import com.gii.common.entity.course.BlueprintCategoryId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlueprintCategoryRepository
    extends JpaRepository<BlueprintCategory, BlueprintCategoryId> {
  List<BlueprintCategory> findByTemplateId(UUID templateId);

  void deleteByTemplateId(UUID templateId);
}
