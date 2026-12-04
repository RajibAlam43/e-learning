package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.common.entity.user.User;
import com.gii.common.enums.PublishStatus;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class CourseDefinitionWorkflowApiIt extends AbstractAdminApiIntegrationTest {
  @Autowired MockMvc mvc;
  private final ObjectMapper json = new ObjectMapper();

  private Map<String, Object> draft(String slug, String mode) {
    var category = category("Category", "Category", "category-" + UUID.randomUUID());
    var body = new HashMap<String, Object>();
    body.put("title", "Course definition");
    body.put("slug", slug);
    body.put("categoryIds", List.of(category.getId()));
    body.put("credits", 3);
    body.put("studyMode", mode);
    body.put("level", "BEGINNER");
    body.put("language", "BN");
    body.put("description", "A complete course description.");
    return body;
  }

  private JsonNode create(User admin, Map<String, Object> body) throws Exception {
    return json.readTree(
        mvc.perform(
                post("/admin/course-blueprints")
                    .with(authentication(adminAuth(admin.getId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  @Test
  void creationSavesSelectedPrerequisiteCoursesAsAcademicLinks() throws Exception {
    var admin = user("Admin", "definition-prerequisites@example.test");
    var first = create(admin, draft("prerequisite-first", "COHORT_BASED"));
    var second = create(admin, draft("prerequisite-second", "COHORT_BASED"));
    var body = draft("requires-both", "COHORT_BASED");
    body.put(
        "prerequisiteCourseIds",
        List.of(first.path("courseId").asText(), second.path("courseId").asText()));
    var created = create(admin, body);
    mvc.perform(
            get("/admin/courses/{id}/prerequisites", created.path("courseId").asText())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.requiredCourses.length()").value(2));
  }

  @Test
  void cohortCreationHasNoOfferingAndBlueprintCurriculumIsIndependentlyCopied() throws Exception {
    var admin = user("Admin", "definition-admin@example.test");
    var blueprint = create(admin, draft("new-definition", "COHORT_BASED"));
    var id = UUID.fromString(blueprint.path("courseId").asText());
    assertThat(blueprint.path("blueprint").asBoolean()).isTrue();
    assertThat(courseRepository.findByTemplateId(id)).isEmpty();
    var section =
        json.readTree(
            mvc.perform(
                    post("/admin/courses/" + id + "/sections")
                        .with(authentication(adminAuth(admin.getId())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            "{\"title\":\"Blueprint section\",\"slug\":\"intro\",\"position\":1}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
    var sectionId = UUID.fromString(section.path("sectionId").asText());
    var template = courseSectionRepository.findById(sectionId).orElseThrow();
    assertThat(template.getCourse()).isNull();
    var lesson = lesson(null, template, 1);
    var semester = academicSemester();
    var offering =
        json.readTree(
            mvc.perform(
                    post("/admin/course-blueprints/" + id + "/offerings")
                        .with(authentication(adminAuth(admin.getId())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            json.writeValueAsString(
                                Map.of(
                                    "slug",
                                    "spring-run",
                                    "priceBdt",
                                    1000,
                                    "studyMode",
                                    "COHORT_BASED",
                                    "semesterId",
                                    semester.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blueprint").value(false))
                .andExpect(jsonPath("$.sections[0].status").value("DRAFT"))
                .andReturn()
                .getResponse()
                .getContentAsString());
    var offeringId = UUID.fromString(offering.path("courseId").asText());
    assertThat(offering.path("sections").get(0).path("sectionId").asText())
        .isNotEqualTo(sectionId.toString());
    mvc.perform(
            patch("/admin/course-blueprints/" + id)
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Changed blueprint\",\"lessonCount\":19}"))
        .andExpect(status().isOk());
    mvc.perform(get("/admin/courses/" + offeringId).with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Course definition"));
    mvc.perform(
            get("/instructor/courses/" + id + "/student-preview/lessons/" + lesson.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk());
    var teacher = user("Teacher", "definition-teacher@example.test");
    assignment(courseRepository.findById(offeringId).orElseThrow(), teacher);
    var auth =
        new UsernamePasswordAuthenticationToken(
            teacher.getId(), null, List.of(new SimpleGrantedAuthority("ROLE_INSTRUCTOR")));
    mvc.perform(get("/admin/course-blueprints/" + id).with(authentication(auth)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/instructor/courses/" + id + "/student-preview").with(authentication(auth)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/admin/courses/" + offeringId).with(authentication(auth)))
        .andExpect(status().isOk());
  }

  @Test
  void selfPacedCreationMakesOneDirectLearningCourseAndRejectsExtraOfferings() throws Exception {
    var admin = user("Admin", "self-paced-definition@example.test");
    var body = draft("self-paced-definition", "SELF_PACED");
    body.put("priceBdt", 500);
    body.put("accessDurationDays", 180);
    var course = create(admin, body);
    var templateId = UUID.fromString(course.path("courseTemplateId").asText());
    assertThat(course.path("blueprint").asBoolean()).isFalse();
    assertThat(courseRepository.findByTemplateId(templateId)).hasSize(1);
    assertThat(course.path("startsAt").isNull()).isTrue();
    mvc.perform(
            post("/admin/course-blueprints/" + templateId + "/offerings")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "slug",
                            "extra-self-paced",
                            "priceBdt",
                            500,
                            "studyMode",
                            "SELF_PACED"))))
        .andExpect(status().isConflict());
    mvc.perform(
            patch("/admin/courses/" + course.path("courseId").asText())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"startsAt\":\"2030-01-01T00:00:00Z\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void prohibitedFieldsAreRejectedAndErrorsHaveMatchingRequestReferences() throws Exception {
    var admin = user("Admin", "definition-validation@example.test");
    for (String mode : List.of("COHORT_BASED", "SELF_PACED")) {
      var body = draft("invalid-" + mode, mode);
      body.put("startsAt", "2030-01-01T00:00:00Z");
      var response =
          mvc.perform(
                  post("/admin/course-blueprints")
                      .with(authentication(adminAuth(admin.getId())))
                      .contentType(MediaType.APPLICATION_JSON)
                      .content(json.writeValueAsString(body)))
              .andExpect(status().isBadRequest())
              .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("dates")))
              .andExpect(jsonPath("$.requestId").isString())
              .andExpect(header().exists("X-Request-ID"))
              .andReturn()
              .getResponse();
      assertThat(json.readTree(response.getContentAsString()).path("requestId").asText())
          .isEqualTo(response.getHeader("X-Request-ID"));
    }
    var body = draft("invalid-price", "COHORT_BASED");
    body.put("priceBdt", 100);
    mvc.perform(
            post("/admin/course-blueprints")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isBadRequest());
    body.remove("priceBdt");
    body.put("instructorId", admin.getId());
    mvc.perform(
            post("/admin/course-blueprints")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isBadRequest());
    body.remove("instructorId");
    body.remove("credits");
    mvc.perform(
            post("/admin/course-blueprints")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("credits"));
  }

  @Test
  void programCanAdvertiseBlueprintBeforeAnyOfferingExists() throws Exception {
    var admin = user("Admin", "definition-program@example.test");
    var definition = create(admin, draft("planned-definition", "COHORT_BASED"));
    final var id = UUID.fromString(definition.path("courseId").asText());
    var program = collection("Program", "program-with-plan", admin, PublishStatus.PUBLISHED);
    program.setType(com.gii.common.enums.CollectionType.DIPLOMA);
    program.setRequiredCredits(3);
    program.setElectiveCreditLimit(0);
    program.setExpectedDurationMonths(12);
    collectionRepository.saveAndFlush(program);
    mvc.perform(
            post("/admin/collections/" + program.getId() + "/courses")
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "items",
                            List.of(Map.of("courseId", id, "position", 1, "isMandatory", true))))))
        .andExpect(status().isOk());
    mvc.perform(get("/public/collections/program-with-plan"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courses[0].title").value("Course definition"))
        .andExpect(jsonPath("$.courses[0].offerings.length()").value(0));
    assertThat(courseRepository.findByTemplateId(id)).isEmpty();
  }

  @Test
  void exportWorkflowSchema() throws Exception {
    var body =
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/admin/course-blueprints'].post").exists())
            .andReturn()
            .getResponse()
            .getContentAsString();
    var file = java.nio.file.Path.of("build/openapi/course-workflow.json");
    java.nio.file.Files.createDirectories(file.getParent());
    java.nio.file.Files.writeString(file, body);
  }
}
