package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.common.entity.course.LessonResource;
import com.gii.common.enums.LessonResourceType;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.ReleaseType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@TestPropertySource(
    properties = {
      "storage.r2.account-id=test-account", "storage.r2.access-key-id=test-access",
      "storage.r2.secret-access-key=test-secret", "storage.r2.bucket=test-private-bucket"
    })
class CourseStudentPreviewApiIt extends AbstractAdminApiIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;

  private UsernamePasswordAuthenticationToken auth(UUID userId, String role) {
    return new UsernamePasswordAuthenticationToken(
        userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
  }

  private String preview(UUID id) {
    return "/instructor/courses/" + id + "/student-preview";
  }

  @Test
  void onlyAdminsAndAssignedTeachersCanPreviewWithoutEnrollment() throws Exception {
    var admin = user("Admin", "preview-admin@example.test");
    var teacher = user("Teacher", "preview-teacher@example.test");
    final var other = user("Other", "preview-other@example.test");
    var course = course("Preview", "preview-roles", admin, PublishStatus.DRAFT);
    assignment(course, teacher);
    mvc.perform(get(preview(course.getId())).with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk());
    mvc.perform(
            get(preview(course.getId())).with(authentication(auth(teacher.getId(), "INSTRUCTOR"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enrollmentStatus").value("ACTIVE"));
    mvc.perform(
            get(preview(course.getId())).with(authentication(auth(other.getId(), "INSTRUCTOR"))))
        .andExpect(status().isForbidden());
    mvc.perform(get(preview(course.getId())).with(authentication(auth(teacher.getId(), "STUDENT"))))
        .andExpect(status().isForbidden());
    mvc.perform(get(preview(course.getId()))).andExpect(status().isForbidden());
    assertThat(enrollmentRepository.count()).isZero();
  }

  @Test
  void previewReusesStudentResponsesAndDoesNotWriteLearningOrPaymentRecords() throws Exception {
    var admin = user("Admin", "preview-content@example.test");
    var course = course("Preview", "preview-content", admin, PublishStatus.DRAFT);
    var section = section(course, 1);
    section.setStatus(PublishStatus.PUBLISHED);
    courseSectionRepository.saveAndFlush(section);
    var lesson = lesson(course, section, 1);
    lesson.setStatus(PublishStatus.PUBLISHED);
    lessonRepository.saveAndFlush(lesson);
    var media = mediaAsset(lesson, "preview-playback");
    media.setProvider(com.gii.common.enums.MediaProvider.YOUTUBE);
    media.setProviderAssetId("sample-video");
    mediaAssetRepository.saveAndFlush(media);
    lessonResourceRepository.saveAndFlush(
        LessonResource.builder()
            .lesson(lesson)
            .title("Reading.pdf")
            .resourceType(LessonResourceType.PDF)
            .fileObjectKey("lessons/reading.pdf")
            .mimeType("application/pdf")
            .position(1)
            .build());
    var quiz = quiz(course, "Knowledge check");
    quiz.setStatus(PublishStatus.PUBLISHED);
    quizRepository.saveAndFlush(quiz);
    var question = question(quiz, 1, "What have you learned?");
    choice(question, "First", true);
    choice(question, "Second", false);
    var live = liveClass(course, section, lesson);
    var before = recordCounts();
    var authentication = authentication(adminAuth(admin.getId()));
    mvc.perform(get(preview(course.getId())).with(authentication))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedItems").value(0))
        .andExpect(jsonPath("$.hasCertificate").value(false))
        .andExpect(jsonPath("$.sections[0].items.length()").value(3))
        .andExpect(
            jsonPath("$.sections[0].items[2].liveClass.liveClassId")
                .value(live.getId().toString()));
    mvc.perform(get(preview(course.getId()) + "/lessons/" + lesson.getId()).with(authentication))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userProgress.completed").value(false))
        .andExpect(jsonPath("$.resources[0].viewUrl").isString());
    mvc.perform(
            get(preview(course.getId()) + "/lessons/" + lesson.getId() + "/playback")
                .with(authentication))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.playbackUrl").isString());
    mvc.perform(get(preview(course.getId()) + "/quizzes/" + quiz.getId()).with(authentication))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalAttempts").value(0))
        .andExpect(jsonPath("$.questions[0].choices[0].isCorrect").doesNotExist());
    assertThat(recordCounts()).isEqualTo(before);
    // The normal student route still requires an actual enrollment.
    mvc.perform(
            get("/learn/courses/" + course.getId() + "/lessons/" + lesson.getId())
                .with(authentication))
        .andExpect(status().isForbidden());
  }

  @Test
  void draftAndUnreleasedContentRemainHiddenAndLocked() throws Exception {
    var admin = user("Admin", "preview-release@example.test");
    var course = course("Preview", "preview-release", admin, PublishStatus.PUBLISHED);
    var section = section(course, 1);
    section.setStatus(PublishStatus.PUBLISHED);
    courseSectionRepository.saveAndFlush(section);
    final var draft = lesson(course, section, 1);
    var delayed = lesson(course, section, 2);
    delayed.setStatus(PublishStatus.PUBLISHED);
    delayed.setReleaseType(ReleaseType.RELATIVE_DAYS);
    delayed.setUnlockAfterDays(2);
    lessonRepository.saveAndFlush(delayed);
    var hiddenSection = section(course, 2);
    var hiddenLesson = lesson(course, hiddenSection, 1);
    hiddenLesson.setStatus(PublishStatus.PUBLISHED);
    lessonRepository.saveAndFlush(hiddenLesson);
    var auth = authentication(adminAuth(admin.getId()));
    mvc.perform(get(preview(course.getId())).with(auth))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sections.length()").value(1))
        .andExpect(jsonPath("$.sections[0].lessons.length()").value(1))
        .andExpect(jsonPath("$.sections[0].lessons[0].isAccessible").value(false));
    mvc.perform(get(preview(course.getId()) + "/lessons/" + draft.getId()).with(auth))
        .andExpect(status().isNotFound());
    mvc.perform(get(preview(course.getId()) + "/lessons/" + hiddenLesson.getId()).with(auth))
        .andExpect(status().isNotFound());
    mvc.perform(get(preview(course.getId()) + "/lessons/" + delayed.getId()).with(auth))
        .andExpect(status().isForbidden());
    section.setReleaseType(ReleaseType.FIXED_DATE);
    section.setReleaseAt(Instant.now().plusSeconds(86400));
    courseSectionRepository.saveAndFlush(section);
    var quiz = quiz(course, "Locked quiz");
    quiz.setStatus(PublishStatus.PUBLISHED);
    quizRepository.saveAndFlush(quiz);
    mvc.perform(get(preview(course.getId()) + "/quizzes/" + quiz.getId()).with(auth))
        .andExpect(status().isForbidden());
  }

  @Test
  void lessonPlaybackAndQuizCannotBeReadThroughAnotherOffering() throws Exception {
    var admin = user("Admin", "preview-scope@example.test");
    final var one = course("One", "preview-one", admin, PublishStatus.PUBLISHED);
    var two = course("Two", "preview-two", admin, PublishStatus.PUBLISHED);
    var section = section(two, 1);
    section.setStatus(PublishStatus.PUBLISHED);
    courseSectionRepository.saveAndFlush(section);
    var lesson = lesson(two, section, 1);
    lesson.setStatus(PublishStatus.PUBLISHED);
    lessonRepository.saveAndFlush(lesson);
    var quiz = quiz(two, "Other quiz");
    quiz.setStatus(PublishStatus.PUBLISHED);
    quizRepository.saveAndFlush(quiz);
    var auth = authentication(adminAuth(admin.getId()));
    for (String suffix :
        List.of(
            "/lessons/" + lesson.getId(),
            "/lessons/" + lesson.getId() + "/playback",
            "/quizzes/" + quiz.getId())) {
      mvc.perform(get(preview(one.getId()) + suffix).with(auth)).andExpect(status().isNotFound());
    }
  }

  @Test
  void schemaDocumentsReadOnlyStudentPreview() throws Exception {
    var body =
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(
                jsonPath("$.paths['/instructor/courses/{courseId}/student-preview'].get").exists())
            .andExpect(
                jsonPath("$.paths['/instructor/courses/{courseId}/student-preview'].post")
                    .doesNotExist())
            .andReturn()
            .getResponse()
            .getContentAsString();
    var path = java.nio.file.Path.of("build/openapi/student-preview.json");
    java.nio.file.Files.createDirectories(path.getParent());
    java.nio.file.Files.writeString(path, body);
  }

  private Map<String, Long> recordCounts() {
    var counts = new java.util.HashMap<String, Long>();
    for (String table :
        List.of(
            "enrollments",
            "lesson_progress",
            "quiz_attempts",
            "orders",
            "live_class_registrants",
            "live_class_attendance")) {
      counts.put(table, jdbc.queryForObject("select count(*) from " + table, Long.class));
    }
    return counts;
  }
}
