package com.gii.api.lessonapi;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.api.service.storage.R2PresignedUrlService;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.LessonResourcePurpose;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.ReleaseType;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

class LessonResourcesApiIt extends AbstractLessonApiIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @MockitoBean private R2PresignedUrlService r2PresignedUrlService;

  @AfterEach
  void cleanup() {
    cleanupLessonData();
  }

  @Test
  void resourcesAndDownloadUrlReturnForAccessibleLesson() throws Exception {
    var creator = user("Creator", "creator-rsrc@example.com");
    var student = user("Student", "student-rsrc@example.com");
    var course = course("Course R", "course-r", creator, PublishStatus.PUBLISHED);
    var sec = section(course, 1, PublishStatus.PUBLISHED);
    var lesson =
        lesson(course, sec, 1, PublishStatus.PUBLISHED, false, ReleaseType.IMMEDIATE, null, null);
    lesson.setLessonType(com.gii.common.enums.LessonType.PDF);
    lessonRepository.save(lesson);
    enrollment(student, course, EnrollmentStatus.ACTIVE, Instant.now().plusSeconds(3600));
    var resourceA = resource(lesson, 2, "Appendix");
    var resourceB = resource(lesson, 1, "Workbook");
    when(r2PresignedUrlService.generateDownloadUrl(any(), any(), any()))
        .thenReturn(
            new R2PresignedUrlService.PresignedDownload(
                "https://signed.test/file", Instant.now().plusSeconds(600)));
    when(r2PresignedUrlService.generateDownloadUrl(
            any(), any(), any(), eq(R2PresignedUrlService.Disposition.INLINE)))
        .thenReturn(
            new R2PresignedUrlService.PresignedDownload(
                "https://signed.test/view", Instant.now().plusSeconds(600)));

    mockMvc
        .perform(
            get(
                    "/learn/courses/{courseId}/lessons/{lessonId}/resources",
                    course.getId(),
                    lesson.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].resourceId").value(resourceB.getId().toString()))
        .andExpect(jsonPath("$[0].viewUrl").value("https://signed.test/view"))
        .andExpect(jsonPath("$[1].resourceId").value(resourceA.getId().toString()));

    mockMvc
        .perform(
            get(
                    "/learn/courses/{courseId}/resources/{resourceId}/download-url",
                    course.getId(),
                    resourceB.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.downloadUrl").value("https://signed.test/file"))
        .andExpect(jsonPath("$.fileName").value("Workbook.pdf"));
  }

  @Test
  void lessonContentSeparatesPrimaryPdfFromSupplementaryResources() throws Exception {
    var creator = user("PDF Creator", "pdf-content-creator@example.com");
    var student = user("PDF Student", "pdf-content-student@example.com");
    var course = course("PDF Content", "pdf-content", creator, PublishStatus.PUBLISHED);
    var sec = section(course, 1, PublishStatus.PUBLISHED);
    var lesson =
        lesson(course, sec, 1, PublishStatus.PUBLISHED, false, ReleaseType.IMMEDIATE, null, null);
    enrollment(student, course, EnrollmentStatus.ACTIVE, Instant.now().plusSeconds(3600));
    var primary = resource(lesson, 1, "Main PDF");
    primary.setPurpose(LessonResourcePurpose.PRIMARY_CONTENT);
    lessonResourceRepository.save(primary);
    var supplementary = resource(lesson, 2, "Workbook");
    when(r2PresignedUrlService.generateDownloadUrl(
            any(), any(), any(), eq(R2PresignedUrlService.Disposition.ATTACHMENT)))
        .thenReturn(
            new R2PresignedUrlService.PresignedDownload(
                "https://signed.test/download", Instant.now().plusSeconds(600)));
    when(r2PresignedUrlService.generateDownloadUrl(
            any(), any(), any(), eq(R2PresignedUrlService.Disposition.INLINE)))
        .thenReturn(
            new R2PresignedUrlService.PresignedDownload(
                "https://signed.test/view", Instant.now().plusSeconds(600)));

    mockMvc
        .perform(
            get("/learn/lessons/{lessonId}", lesson.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.primaryResource.resourceId").value(primary.getId().toString()))
        .andExpect(jsonPath("$.primaryResource.purpose").value("PRIMARY_CONTENT"))
        .andExpect(jsonPath("$.primaryResource.downloadUrl").value("https://signed.test/download"))
        .andExpect(jsonPath("$.primaryResource.viewUrl").value("https://signed.test/view"))
        .andExpect(jsonPath("$.resources.length()").value(1))
        .andExpect(jsonPath("$.resources[0].resourceId").value(supplementary.getId().toString()))
        .andExpect(jsonPath("$.resources[0].purpose").value("SUPPLEMENTARY"));

    mockMvc
        .perform(
            get("/learn/lessons/{lessonId}/resources", lesson.getId())
                .with(authentication(studentAuth(student.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].resourceId").value(supplementary.getId().toString()));
  }
}
