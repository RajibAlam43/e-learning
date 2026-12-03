package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.InstructorRole;
import com.gii.common.enums.PublishStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

class OfferingSnapshotsApiIt extends AbstractAdminApiIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired com.gii.api.service.lesson.LessonAccessService lessonAccess;
  final ObjectMapper json = new ObjectMapper();

  @AfterEach
  void cleanup() {
    cleanupAdminData();
  }

  Authentication teacher(UUID id) {
    return new UsernamePasswordAuthenticationToken(
        id, null, List.of(new SimpleGrantedAuthority("ROLE_INSTRUCTOR")));
  }

  @Test
  void blueprintCopiesContentAsDraftAndLaterEditsNeverChangeExistingOfferings() throws Exception {
    var admin = user("Admin", "snapshot-admin@example.com");
    var original = course("Arabic blueprint", "arabic-source", admin, PublishStatus.PUBLISHED);
    var section = section(original, 1);
    section.setStatus(PublishStatus.PUBLISHED);
    courseSectionRepository.saveAndFlush(section);
    var lesson = lesson(original, section, 1);
    lesson.setStatus(PublishStatus.PUBLISHED);
    lessonRepository.saveAndFlush(lesson);
    original.setLessonCount(12);
    original.setVideoCount(9);
    courseRepository.saveAndFlush(original);
    mvc.perform(
            post("/admin/courses/{id}/live-classes", original.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"sectionId\":\""
                        + section.getId()
                        + "\",\"position\":2,\"title\":\"Weekly discussion\",\"isMandatory\""
                        + ":true}"))
        .andExpect(status().isOk());
    mvc.perform(
            put("/admin/courses/{id}/blueprint", original.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sections[0].items.length()").value(2));
    String copy =
        mvc.perform(
                post("/admin/courses/{id}/offerings", original.getId())
                    .with(authentication(adminAuth(admin.getId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"slug\":\"arabic-copy\",\"priceBdt\":100,\"studyMode\":\"SELF_PACED\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.lessonCount").value(12))
            .andExpect(jsonPath("$.sections[0].status").value("DRAFT"))
            .andExpect(jsonPath("$.sections[0].items[0].lesson.status").value("DRAFT"))
            .andExpect(jsonPath("$.sections[0].items[1].liveClass.scheduled").value(false))
            .andReturn()
            .getResponse()
            .getContentAsString();
    final UUID copyId = UUID.fromString(json.readTree(copy).path("courseId").asText());
    var plannedSection =
        courseSectionRepository
            .findByTemplateIdAndCourseIsNullOrderByPositionAsc(original.getTemplate().getId())
            .getFirst();
    plannedSection.setStatus(PublishStatus.PUBLISHED);
    courseSectionRepository.saveAndFlush(plannedSection);
    var plannedLesson =
        lessonRepository.findBySectionIdOrderByPositionAsc(plannedSection.getId()).getFirst();
    plannedLesson.setStatus(PublishStatus.PUBLISHED);
    lessonRepository.saveAndFlush(plannedLesson);
    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> lessonAccess.requirePublishedLesson(plannedLesson.getId()))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
        .hasMessageContaining("404");
    assertThat(json.readTree(copy).path("sections").get(0).path("sectionId").asText())
        .isNotEqualTo(section.getId().toString());
    mvc.perform(
            patch("/admin/courses/{id}", original.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Updated definition\",\"lessonCount\":25}"))
        .andExpect(status().isOk());
    mvc.perform(
            put("/admin/courses/{id}/blueprint", original.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk());
    mvc.perform(get("/admin/courses/{id}", copyId).with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Arabic blueprint"))
        .andExpect(jsonPath("$.lessonCount").value(12))
        .andExpect(jsonPath("$.sections.length()").value(1));
    mvc.perform(
            post("/admin/courses/{id}/offerings", original.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"slug\":\"arabic-empty\",\"priceBdt\":100,\"studyMode\":\"SELF_"
                        + "PACED\",\"copyContent\":false}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value("Updated definition"))
        .andExpect(jsonPath("$.lessonCount").value(25))
        .andExpect(jsonPath("$.sections.length()").value(0))
        .andExpect(jsonPath("$.courseTemplateId").value(original.getTemplate().getId().toString()));
  }

  @Test
  void publicProgramAdvertisesBlueprintOnceAndLetsStudentsInspectItsPublishedOfferings()
      throws Exception {
    var admin = user("Admin", "program-offerings@example.com");
    var original = course("Blueprint Arabic", "program-arabic-a", admin, PublishStatus.PUBLISHED);
    var sourceSection = section(original, 1);
    sourceSection.setTitle("Blueprint reading outline");
    sourceSection.setTitleEn("Blueprint reading outline");
    sourceSection.setStatus(PublishStatus.PUBLISHED);
    courseSectionRepository.saveAndFlush(sourceSection);
    mvc.perform(
            put("/admin/courses/{id}/blueprint", original.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk());
    sourceSection.setTitle("Changed offering outline");
    sourceSection.setTitleEn("Changed offering outline");
    courseSectionRepository.saveAndFlush(sourceSection);
    var blueprintSection =
        courseSectionRepository
            .findByTemplateIdAndCourseIsNullOrderByPositionAsc(original.getTemplate().getId())
            .getFirst();
    var futureBlueprintSection =
        com.gii.common.entity.course.CourseSection.builder()
            .template(original.getTemplate())
            .title("Future blueprint section")
            .slug("draft-outline")
            .position(2)
            .status(PublishStatus.DRAFT)
            .build();
    courseSectionRepository.saveAndFlush(futureBlueprintSection);
    var program = collection("Diploma", "blueprint-program", admin, PublishStatus.PUBLISHED);
    collectionCourse(program, original, 1, true);
    String copied =
        mvc.perform(
                post("/admin/courses/{id}/offerings", original.getId())
                    .with(authentication(adminAuth(admin.getId())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"slug\":\"program-arabic-b\",\"priceBdt\":100,\"studyMode\":\"S"
                            + "ELF_PACED\",\"copyContent\":false}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    UUID copyId = UUID.fromString(json.readTree(copied).path("courseId").asText());
    mvc.perform(
            patch("/admin/courses/{id}", copyId)
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Evening batch\",\"lessonCount\":24}"))
        .andExpect(status().isOk());
    var copiedCourse = courseRepository.findById(copyId).orElseThrow();
    var copiedSection = section(copiedCourse, 1);
    lesson(copiedCourse, copiedSection, 1);
    mvc.perform(
            post("/admin/courses/{id}/publish", copyId)
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk());
    mvc.perform(get("/public/collections/blueprint-program"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courses.length()").value(1))
        .andExpect(jsonPath("$.courses[0].title").value("Blueprint Arabic"))
        .andExpect(jsonPath("$.courses[0].sections.length()").value(2))
        .andExpect(
            jsonPath("$.courses[0].sections[0].id").value(blueprintSection.getId().toString()))
        .andExpect(jsonPath("$.courses[0].sections[0].title").value("Blueprint reading outline"))
        .andExpect(jsonPath("$.courses[0].sections[0].items").isEmpty())
        .andExpect(jsonPath("$.courses[0].sections[1].title").value("Future blueprint section"))
        .andExpect(
            jsonPath("$.courses[0].courseTemplateId")
                .value(original.getTemplate().getId().toString()))
        .andExpect(jsonPath("$.courses[0].offerings.length()").value(2))
        .andExpect(
            jsonPath("$.courses[0].offerings[?(@.courseId == '%s')].title".formatted(copyId))
                .value("Evening batch"));
  }

  @Test
  void everyAssignedTeacherCanManageContentButCannotTouchOtherOfferingsOrAdminSettings()
      throws Exception {
    var admin = user("Admin", "teacher-scope-admin@example.com");
    var first = course("Assigned", "assigned-offering", admin);
    var other = course("Other", "other-offering", admin);
    var section = section(first, 1);
    var lesson = lesson(first, section, 1);
    var otherSection = section(other, 1);
    final var otherLesson = lesson(other, otherSection, 1);
    var lead = user("Lead", "scope-lead@example.com");
    var assistant = user("Assistant", "scope-assistant@example.com");
    assignment(first, lead);
    var link = assignment(first, assistant);
    link.setRole(InstructorRole.ASSISTANT);
    courseInstructorRepository.saveAndFlush(link);
    int resourcePosition = 1;
    for (var assigned : List.of(lead, assistant)) {
      var auth = teacher(assigned.getId());
      mvc.perform(get("/admin/courses/{id}", first.getId()).with(authentication(auth)))
          .andExpect(status().isOk());
      mvc.perform(
              patch("/instructor/courses/{id}", first.getId())
                  .with(authentication(auth))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"title\":\"Teacher edited\",\"lessonCount\":18}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.lessonCount").value(18));
      mvc.perform(post("/admin/lessons/{id}/publish", lesson.getId()).with(authentication(auth)))
          .andExpect(status().isOk());
      mvc.perform(post("/admin/lessons/{id}/unpublish", lesson.getId()).with(authentication(auth)))
          .andExpect(status().isOk());
      mvc.perform(
              post("/admin/lessons/{id}/resources", lesson.getId())
                  .with(authentication(auth))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      "{\"title\":\"Study guide\",\"resourceType\":\"PDF\",\"purpose\":"
                          + "\"SUPPLEMENTARY\",\"mimeType\":\"application/pdf\",\"objectKey\":"
                          + "\"lesson-resources/"
                          + lesson.getId()
                          + "/guide-12345678.pdf\",\"position\":"
                          + resourcePosition++
                          + "}"))
          .andExpect(status().isCreated());
      mvc.perform(
              post("/admin/lessons/{id}/resources/upload-url", otherLesson.getId())
                  .with(authentication(auth))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      "{\"filename\":\"guide.pdf\",\"contentType\":\"application/pdf\","
                          + "\"sizeBytes\":1024}"))
          .andExpect(status().isForbidden());
      mvc.perform(get("/admin/lessons/{id}", otherLesson.getId()).with(authentication(auth)))
          .andExpect(status().isForbidden());
      mvc.perform(
              patch("/instructor/courses/{id}", other.getId())
                  .with(authentication(auth))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"title\":\"Forbidden\"}"))
          .andExpect(status().isForbidden());
      mvc.perform(
              patch("/admin/courses/{id}", first.getId())
                  .with(authentication(auth))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"priceBdt\":0}"))
          .andExpect(status().isForbidden());
      mvc.perform(put("/admin/courses/{id}/blueprint", first.getId()).with(authentication(auth)))
          .andExpect(status().isForbidden());
      for (String body :
          List.of(
              "{\"priceBdt\":0}", "{\"credits\":6}", "{\"capacity\":1}", "{\"semesterId\":null}")) {
        mvc.perform(
                patch("/instructor/courses/{id}", first.getId())
                    .with(authentication(auth))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
            .andExpect(status().isBadRequest());
      }
    }
    assertThat(
            courseTemplateRepository.findById(first.getTemplate().getId()).orElseThrow().getTitle())
        .isEqualTo("Assigned");
    var learner = user("Learner", "scope-learner@example.com");
    enrollment(learner, first, EnrollmentStatus.ACTIVE);
    mvc.perform(
            get("/instructor/courses/{id}/students", first.getId())
                .with(authentication(teacher(assistant.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].name").value("Learner"));
    mvc.perform(
            post("/instructor/courses/{id}/announcements", first.getId())
                .with(authentication(teacher(assistant.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"title\":\"This week\",\"content\":\"Please read the PDF before class.\"}"))
        .andExpect(status().isCreated());
    mvc.perform(
            get("/instructor/courses/{id}/announcements", first.getId())
                .with(authentication(teacher(lead.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].title").value("This week"));
    mvc.perform(
            get("/instructor/courses/{id}/students", other.getId())
                .with(authentication(teacher(assistant.getId()))))
        .andExpect(status().isForbidden());
  }
}
