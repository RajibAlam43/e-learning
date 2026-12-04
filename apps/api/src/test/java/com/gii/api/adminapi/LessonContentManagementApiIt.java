package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.common.entity.course.Lesson;
import com.gii.common.entity.course.LessonResource;
import com.gii.common.entity.course.MuxVideoUpload;
import com.gii.common.enums.LessonResourcePurpose;
import com.gii.common.enums.LessonResourceType;
import com.gii.common.enums.LessonType;
import com.gii.common.enums.MuxUploadStatus;
import com.gii.common.enums.PublishStatus;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class LessonContentManagementApiIt extends AbstractAdminApiIntegrationTest {
  @Autowired MockMvc mvc;

  private LessonResource resource(Lesson lesson, LessonResourcePurpose purpose, int position) {
    return lessonResourceRepository.saveAndFlush(
        LessonResource.builder()
            .lesson(lesson)
            .title("Reading " + position)
            .resourceType(LessonResourceType.PDF)
            .purpose(purpose)
            .mimeType("application/pdf")
            .fileObjectKey("lesson-resources/" + lesson.getId() + "/reading-1234abcd.pdf")
            .position(position)
            .build());
  }

  private MuxVideoUpload upload(Lesson lesson) {
    return muxVideoUploadRepository.saveAndFlush(
        MuxVideoUpload.builder()
            .lesson(lesson)
            .uploadId("upload-" + UUID.randomUUID())
            .filename("lecture.mp4")
            .contentType("video/mp4")
            .sizeBytes(100L)
            .status(MuxUploadStatus.PROCESSING)
            .expiresAt(Instant.now().plusSeconds(3600))
            .build());
  }

  @Test
  void teacherRemovesVideoAndLateWebhookCannotRestoreIt() throws Exception {
    var teacher = user("Teacher", "content-teacher@example.test");
    final var stranger = user("Other teacher", "content-other@example.test");
    var course = course("Course", "content-removal", teacher);
    assignment(course, teacher);
    var lesson = lesson(course, section(course, 1), 1);
    final var asset = mediaAsset(lesson, "playback");
    final var attached = resource(lesson, LessonResourcePurpose.SUPPLEMENTARY, 1);
    final var pending = upload(lesson);
    var secondCourse = course("Other course", "content-removal-other", teacher);
    var secondLesson = lesson(secondCourse, section(secondCourse, 1), 1);
    var copiedAsset = mediaAsset(secondLesson, "playback");
    copiedAsset.setProviderAssetId(asset.getProviderAssetId());
    mediaAssetRepository.saveAndFlush(copiedAsset);
    var role = List.of(new SimpleGrantedAuthority("ROLE_INSTRUCTOR"));
    mvc.perform(
            delete("/admin/lessons/{id}/video", lesson.getId())
                .with(
                    authentication(
                        new UsernamePasswordAuthenticationToken(stranger.getId(), null, role))))
        .andExpect(status().isForbidden());
    mvc.perform(
            delete("/admin/lessons/{id}/video", lesson.getId())
                .with(
                    authentication(
                        new UsernamePasswordAuthenticationToken(teacher.getId(), null, role))))
        .andExpect(status().isNoContent());
    assertThat(mediaAssetRepository.findByLessonId(lesson.getId())).isEmpty();
    assertThat(muxVideoUploadRepository.findByUploadId(pending.getUploadId())).isEmpty();
    assertThat(lessonResourceRepository.findById(attached.getId())).isPresent();
    assertThat(mediaAssetRepository.findByLessonId(secondLesson.getId())).isPresent();
    String body =
        """
        {"id":"late-ready","type":"video.asset.ready","data":{"id":"late-asset",
        "upload_id":"%s","passthrough":"%s","playback_ids":[{"id":"late-playback","policy":"signed"}]}}
        """
            .formatted(pending.getUploadId(), lesson.getId());
    long timestamp = Instant.now().getEpochSecond();
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(
        new SecretKeySpec(
            "test-mux-webhook-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    String signature =
        HexFormat.of()
            .formatHex(mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8)));
    mvc.perform(
            post("/webhooks/mux")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Mux-Signature", "t=" + timestamp + ",v1=" + signature)
                .content(body))
        .andExpect(status().isNoContent());
    assertThat(mediaAssetRepository.findByLessonId(lesson.getId())).isEmpty();
  }

  @Test
  void publishedVideoMustBeUnpublishedBeforeRemovalAndPendingOnlyUploadCanBeRemoved()
      throws Exception {
    var admin = user("Admin", "published-video@example.test");
    var course = course("Course", "published-video", admin);
    var lesson = lesson(course, section(course, 1), 1);
    final var asset = mediaAsset(lesson, "published");
    lesson.setStatus(PublishStatus.PUBLISHED);
    lessonRepository.saveAndFlush(lesson);
    mvc.perform(
            delete("/admin/lessons/{id}/video", lesson.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.detail").value("Unpublish the lesson before removing its main video"));
    assertThat(mediaAssetRepository.findById(asset.getId())).isPresent();
    var pendingLesson = lesson(course, lesson.getSection(), 2);
    final var pending = upload(pendingLesson);
    mvc.perform(
            delete("/admin/lessons/{id}/video", pendingLesson.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isNoContent());
    assertThat(muxVideoUploadRepository.findByUploadId(pending.getUploadId())).isEmpty();
  }

  @Test
  void primaryPdfIsDistinctFromAttachmentsAndCanBeReplacedWithoutLosingItsRole() throws Exception {
    var admin = user("Admin", "primary-pdf@example.test");
    var course = course("Course", "primary-pdf", admin);
    var lesson = lesson(course, section(course, 1), 1);
    lesson.setLessonType(LessonType.PDF);
    lesson.setStatus(PublishStatus.PUBLISHED);
    lessonRepository.saveAndFlush(lesson);
    var main = resource(lesson, LessonResourcePurpose.PRIMARY_CONTENT, 1);
    resource(lesson, LessonResourcePurpose.SUPPLEMENTARY, 3);
    resource(lesson, LessonResourcePurpose.SUPPLEMENTARY, 5);
    mvc.perform(
            get("/admin/lessons/{id}", lesson.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.primaryResource.resourceId").value(main.getId().toString()))
        .andExpect(jsonPath("$.resources.length()").value(2));
    String key = "lesson-resources/" + lesson.getId() + "/replacement-abcd1234.pdf";
    mvc.perform(
            patch("/admin/lesson-resources/{id}", main.getId())
                .with(authentication(adminAuth(admin.getId())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"objectKey\":\""
                        + key
                        + "\",\"mimeType\":\"application/pdf\",\"resourceType\":\"PDF\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.purpose").value("PRIMARY_CONTENT"))
        .andExpect(jsonPath("$.objectKey").value(key));
    mvc.perform(
            delete("/admin/lesson-resources/{id}", main.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isBadRequest());
  }

  @Test
  void lessonReportsPendingVideoFilenameAndProcessingState() throws Exception {
    var admin = user("Admin", "processing-video@example.test");
    var course = course("Course", "processing-video", admin);
    var lesson = lesson(course, section(course, 1), 1);
    upload(lesson);
    mvc.perform(
            get("/admin/lessons/{id}", lesson.getId())
                .with(authentication(adminAuth(admin.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.videoUpload.status").value("PROCESSING"))
        .andExpect(jsonPath("$.videoUpload.filename").value("lecture.mp4"));
  }
}
