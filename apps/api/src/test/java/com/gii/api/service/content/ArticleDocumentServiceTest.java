package com.gii.api.service.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ArticleDocumentServiceTest {
  private final ArticleDocumentService documents = new ArticleDocumentService();

  @Test
  void incompleteHeadingsAndMarksAreRejectedAsBadDocuments() {
    for (var child :
        List.of(
            Map.of("type", "heading", "attrs", Map.of()),
            Map.of(
                "type",
                "paragraph",
                "content",
                List.of(Map.of("type", "text", "text", "Text", "marks", List.of(Map.of())))))) {
      assertThatThrownBy(
              () -> documents.validate(Map.of("type", "doc", "content", List.of(child)), false))
          .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
  }

  @Test
  void onlySupportedAbsoluteLinkSchemesAreAccepted() {
    for (String url :
        new String[] {
          "relative-path",
          "//example.test",
          "javascript:alert(1)",
          "data:text/html,test",
          "https://bad host"
        }) {
      assertThat(documents.safeLink(url)).as(url).isFalse();
    }
    for (String url :
        new String[] {
          "https://example.test", "HTTPS://example.test", "mailto:author@example.test"
        }) {
      assertThat(documents.safeLink(url)).as(url).isTrue();
    }
  }
}
