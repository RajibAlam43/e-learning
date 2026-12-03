package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.common.entity.course.CourseReview;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.ReviewStatus;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class CourseAdvertisedCountsApiIt extends AbstractAdminApiIntegrationTest {
  @Autowired private MockMvc mvc;
  @Autowired private com.gii.api.service.progress.CourseCompletionService completion;
  private final ObjectMapper json = new ObjectMapper();

  @AfterEach
  void cleanup() {
    cleanupAdminData();
  }

  @Test
  void totalsSurvivePublishingAndAreIndependentAcrossOfferingsWithoutCountingDraftContent()
      throws Exception {
    var admin = user("Counts Admin", "counts-admin@example.com");
    var category = category("Counts", "Counts", "counts");
    String response =
        mvc.perform(
                post("/admin/courses")
                    .with(authentication(adminAuth(admin.getId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"title":"Advertised course","slug":"advertised-course",
                         "categoryIds":["%s"],"priceBdt":100,"level":"BEGINNER",
                         "language":"EN","studyMode":"SELF_PACED",
                         "lessonCount":30,"videoCount":24,"quizCount":6,
                         "liveSessionCount":8,"recordedHoursCount":12}
                        """
                            .formatted(category.getId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lessonCount").value(30))
            .andExpect(jsonPath("$.videoCount").value(24))
            .andExpect(jsonPath("$.quizCount").value(6))
            .andExpect(jsonPath("$.liveSessionCount").value(8))
            .andExpect(jsonPath("$.recordedHoursCount").value(12))
            .andReturn()
            .getResponse()
            .getContentAsString();
    UUID id = UUID.fromString(json.readTree(response).path("courseId").asText());
    var course = courseRepository.findById(id).orElseThrow();
    var section = section(course, 1);
    final var lesson = lesson(course, section, 1);
    quiz(course, "Draft quiz");

    mvc.perform(
            post("/admin/courses/{id}/publish", id).with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk());
    mvc.perform(get("/public/courses/{slug}", course.getSlug()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sections.length()").value(0))
        .andExpect(jsonPath("$.lessonCount").value(30))
        .andExpect(jsonPath("$.videoCount").value(24))
        .andExpect(jsonPath("$.quizCount").value(6))
        .andExpect(jsonPath("$.liveSessionCount").value(8))
        .andExpect(jsonPath("$.recordedHoursCount").value(12));
    section.setStatus(PublishStatus.PUBLISHED);
    section.setIsMandatory(true);
    courseSectionRepository.saveAndFlush(section);
    lesson.setStatus(PublishStatus.PUBLISHED);
    lesson.setIsMandatory(true);
    lessonRepository.saveAndFlush(lesson);
    assertThat(completion.get(admin.getId(), id).totalLessons()).isEqualTo(1);
    assertThat(completion.get(admin.getId(), id).totalQuizzes()).isZero();
    mvc.perform(get("/public/courses/{slug}", course.getSlug()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sections[0].lessons.length()").value(1))
        .andExpect(jsonPath("$.lessonCount").value(30))
        .andExpect(jsonPath("$.quizCount").value(6));
    mvc.perform(get("/public/courses"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].lessonCount").value(30))
        .andExpect(jsonPath("$.content[0].videoCount").value(24))
        .andExpect(jsonPath("$.content[0].quizCount").value(6))
        .andExpect(jsonPath("$.content[0].liveSessionCount").value(8));

    String cohort =
        mvc.perform(
                post("/admin/courses/{id}/offerings", id)
                    .with(authentication(adminAuth(admin.getId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"slug\":\"advertised-second\",\"priceBdt\":100,\"studyMode\":\"SELF_PACED\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.lessonCount").value(30))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String cohortId = json.readTree(cohort).path("courseId").asText();
    mvc.perform(
            patch("/admin/courses/{id}", cohortId)
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"lessonCount\":40,\"videoCount\":32,\"quizCount\":0,\"liveSessionCount\":0,\"recordedHoursCount\":16}"))
        .andExpect(status().isOk());
    mvc.perform(get("/public/courses/{slug}", course.getSlug()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lessonCount").value(30))
        .andExpect(jsonPath("$.videoCount").value(24))
        .andExpect(jsonPath("$.quizCount").value(6))
        .andExpect(jsonPath("$.liveSessionCount").value(8))
        .andExpect(jsonPath("$.recordedHoursCount").value(12));
    mvc.perform(
            patch("/admin/courses/{id}", id)
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"shortDescription\":\"Updated\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lessonCount").value(30))
        .andExpect(jsonPath("$.videoCount").value(24));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "lessonCount",
        "videoCount",
        "quizCount",
        "liveSessionCount",
        "recordedHoursCount"
      })
  void rejectsNegativeTotalsOnCreateAndUpdate(String field) throws Exception {
    var admin = user("Validation Admin", "counts-validation@example.com");
    var category = category("Validation", "Validation", "validation");
    var course = course("Validation", "validation-course", admin);
    mvc.perform(
            patch("/admin/courses/{id}", course.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"" + field + "\":-1}"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/admin/courses")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"title":"Invalid","slug":"invalid","categoryIds":["%s"],
                     "priceBdt":100,"level":"BEGINNER","language":"EN","studyMode":"SELF_PACED","%s":-1}
                    """
                        .formatted(category.getId(), field)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void catalogueAndFeaturedCardsUseOnlyPublishedReviewAggregates() throws Exception {
    var admin = user("Review Admin", "counts-review-admin@example.com");
    var course = course("Reviewed course", "counts-reviewed", admin, PublishStatus.PUBLISHED);
    course.setIsFeatured(true);
    course.setFeaturedPosition(1);
    course.setFeaturedAt(java.time.Instant.now());
    course.setLessonCount(20);
    courseRepository.saveAndFlush(course);
    for (int i = 0; i < 3; i++) {
      var student = user("Reviewer " + i, "counts-review-" + i + "@example.com");
      courseReviewRepository.saveAndFlush(
          CourseReview.builder()
              .course(course)
              .user(student)
              .rating(i == 0 ? 5 : i == 1 ? 3 : 1)
              .reviewText("Course review " + i)
              .status(i < 2 ? ReviewStatus.PUBLISHED : ReviewStatus.PENDING)
              .build());
    }
    mvc.perform(get("/public/courses"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].averageRating").value(4.0))
        .andExpect(jsonPath("$.content[0].totalReviews").value(2));
    mvc.perform(get("/public/courses/featured"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].lessonCount").value(20))
        .andExpect(jsonPath("$[0].averageRating").value(4.0))
        .andExpect(jsonPath("$[0].totalReviews").value(2));
  }
}
