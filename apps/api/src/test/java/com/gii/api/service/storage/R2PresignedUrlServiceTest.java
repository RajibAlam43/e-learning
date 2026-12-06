package com.gii.api.service.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class R2PresignedUrlServiceTest {

  @Test
  void downloadUrlSignsAttachmentDispositionWhileViewerStaysInline() {
    var service =
        new R2PresignedUrlService(
            "test-account", "test-key", "test-secret", "private", "public", 600, 600, "auto");
    var download =
        service.generateDownloadUrl(
            "lessons/notes.pdf",
            "Lesson Notes",
            "application/pdf",
            R2PresignedUrlService.Disposition.ATTACHMENT);
    var viewer =
        service.generateDownloadUrl(
            "lessons/notes.pdf",
            "Lesson Notes",
            "application/pdf",
            R2PresignedUrlService.Disposition.INLINE);
    assertThat(
            URLDecoder.decode(
                URI.create(download.downloadUrl()).getRawQuery(), StandardCharsets.UTF_8))
        .contains("response-content-disposition=attachment; filename=\"Lesson Notes.pdf\"")
        .contains("X-Amz-Signature=");
    assertThat(
            URLDecoder.decode(
                URI.create(viewer.downloadUrl()).getRawQuery(), StandardCharsets.UTF_8))
        .contains("response-content-disposition=inline; filename=\"Lesson Notes.pdf\"");
  }

  @Test
  void addsMimeExtensionWithoutDuplicatingExistingExtension() {
    assertThat(R2PresignedUrlService.resolveDownloadFileName("Lesson Notes", "application/pdf"))
        .isEqualTo("Lesson Notes.pdf");
    assertThat(R2PresignedUrlService.resolveDownloadFileName("Lesson Notes.PDF", "application/pdf"))
        .isEqualTo("Lesson Notes.PDF");
    assertThat(R2PresignedUrlService.resolveDownloadFileName("Diagram", "image/png"))
        .isEqualTo("Diagram.png");
    assertThat(R2PresignedUrlService.resolveDownloadFileName("Photo.jpeg", "image/jpeg"))
        .isEqualTo("Photo.jpeg");
  }
}
