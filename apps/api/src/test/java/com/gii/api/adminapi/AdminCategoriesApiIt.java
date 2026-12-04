package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.common.entity.course.BlueprintCategory;
import com.gii.common.entity.course.CourseCategory;
import com.gii.common.repository.course.BlueprintCategoryRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

class AdminCategoriesApiIt extends AbstractAdminApiIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private BlueprintCategoryRepository blueprintCategoryRepository;

  @AfterEach
  void cleanup() {
    cleanupAdminData();
  }

  @Test
  void createsListsAndUpdatesBilingualCategories() throws Exception {
    var admin = user("Category Admin", "category-admin@example.com");
    var parent = category("প্রযুক্তি", "Technology", "technology");

    mockMvc
        .perform(
            post("/admin/categories")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name":"প্রোগ্রামিং",
                      "nameEn":"Programming",
                      "slug":"programming",
                      "parentId":"%s"
                    }
                    """
                        .formatted(parent.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("প্রোগ্রামিং"))
        .andExpect(jsonPath("$.nameEn").value("Programming"))
        .andExpect(jsonPath("$.parentId").value(parent.getId().toString()));

    var created = categoryRepository.findBySlug("programming").orElseThrow();
    mockMvc
        .perform(
            patch("/admin/categories/{categoryId}", created.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameEn\":\"Software Development\",\"slug\":\"software-development\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nameEn").value("Software Development"))
        .andExpect(jsonPath("$.slug").value("software-development"));

    mockMvc
        .perform(get("/admin/categories").with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2));
  }

  @Test
  void explicitNullClearsParentWhileOmittedParentPreservesIt() throws Exception {
    var admin = user("Category Parent Admin", "category-parent-admin@example.com");
    var parent = category("প্রযুক্তি", "Technology", "technology");
    var child = category("প্রোগ্রামিং", "Programming", "programming");
    child.setParent(parent);
    categoryRepository.save(child);

    mockMvc
        .perform(
            patch("/admin/categories/{categoryId}", child.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameEn\":\"Software Development\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.parentId").value(parent.getId().toString()));

    mockMvc
        .perform(
            patch("/admin/categories/{categoryId}", child.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"parentId\":null}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.parentId").doesNotExist());

    org.assertj.core.api.Assertions.assertThat(
            categoryRepository.findById(child.getId()).orElseThrow().getParent())
        .isNull();
  }

  @Test
  void requiresBothNamesAndUniqueSlug() throws Exception {
    var admin = user("Category Validator", "category-validator@example.com");
    category("প্রযুক্তি", "Technology", "technology");

    mockMvc
        .perform(
            post("/admin/categories")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"ব্যবসা\",\"slug\":\"business\"}"))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            post("/admin/categories")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"অন্য\",\"nameEn\":\"Other\",\"slug\":\"technology\"}"))
        .andExpect(status().isConflict());
  }

  @Test
  void deletesUnusedCategoryAndReturnsNotFoundForMissingCategory() throws Exception {
    var admin = user("Category Deleter", "category-deleter@example.com");
    var category = category("অব্যবহৃত", "Unused", "unused");

    mockMvc
        .perform(
            delete("/admin/categories/{categoryId}", category.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isNoContent());
    assertThat(categoryRepository.existsById(category.getId())).isFalse();
    mockMvc
        .perform(
            delete("/admin/categories/{categoryId}", category.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isNotFound());
  }

  @Test
  void refusesToDeleteCategoriesUsedByOfferingsOrBlueprints() throws Exception {
    final var admin = user("Category Course Admin", "category-course-delete@example.com");
    var offering = course("Categorized Course", "categorized-course", admin);
    var offeringCategory = category("অফারিং", "Offering", "offering-category");
    var blueprintCategory = category("ব্লুপ্রিন্ট", "Blueprint", "blueprint-category");
    courseCategoryRepository.saveAndFlush(
        CourseCategory.builder().course(offering).category(offeringCategory).build());
    blueprintCategoryRepository.saveAndFlush(
        BlueprintCategory.builder()
            .template(offering.getTemplate())
            .category(blueprintCategory)
            .build());

    for (var category : List.of(offeringCategory, blueprintCategory)) {
      mockMvc
          .perform(
              delete("/admin/categories/{categoryId}", category.getId())
                  .with(authentication(adminAuth(admin.getId()))))
          .andExpect(status().isConflict())
          .andExpect(
              jsonPath("$.detail")
                  .value(
                      "Remove this category from its course blueprints and offerings before deleting it"));
      assertThat(categoryRepository.existsById(category.getId())).isTrue();
    }
    assertThat(courseCategoryRepository.findByCourseId(offering.getId())).hasSize(1);
    assertThat(blueprintCategoryRepository.findByTemplateId(offering.getTemplate().getId()))
        .hasSize(1);
  }

  @Test
  void refusesToDeleteCategoryWithSubcategories() throws Exception {
    var admin = user("Category Parent Deleter", "category-parent-delete@example.com");
    var parent = category("প্রযুক্তি", "Technology", "parent-category");
    var child = category("প্রোগ্রামিং", "Programming", "child-category");
    child.setParent(parent);
    categoryRepository.saveAndFlush(child);

    mockMvc
        .perform(
            delete("/admin/categories/{categoryId}", parent.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isConflict())
        .andExpect(
            jsonPath("$.detail")
                .value("Move or delete this category's subcategories before deleting it"));
    assertThat(categoryRepository.existsById(parent.getId())).isTrue();
    assertThat(categoryRepository.existsByParentId(parent.getId())).isTrue();
  }

  @Test
  void instructorCannotEditOrDeleteCategories() throws Exception {
    var instructor = user("Category Teacher", "category-teacher@example.com");
    var category = category("প্রযুক্তি", "Technology", "protected-category");
    var auth =
        new UsernamePasswordAuthenticationToken(
            instructor.getId(), null, List.of(new SimpleGrantedAuthority("ROLE_INSTRUCTOR")));

    mockMvc
        .perform(
            delete("/admin/categories/{categoryId}", category.getId()).with(authentication(auth)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            patch("/admin/categories/{categoryId}", category.getId())
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nameEn\":\"Changed\"}"))
        .andExpect(status().isForbidden());
    assertThat(categoryRepository.findById(category.getId()).orElseThrow().getNameEn())
        .isEqualTo("Technology");
  }
}
