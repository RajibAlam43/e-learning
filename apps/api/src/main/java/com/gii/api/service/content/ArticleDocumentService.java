package com.gii.api.service.content;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ArticleDocumentService {
  private static final Set<String> TYPES =
      Set.of(
          "doc",
          "paragraph",
          "heading",
          "text",
          "bulletList",
          "orderedList",
          "listItem",
          "blockquote",
          "hardBreak",
          "horizontalRule");
  private static final Set<String> MARKS = Set.of("bold", "italic", "underline", "strike", "link");

  public void validate(Map<String, Object> doc, boolean requireText) {
    if (doc == null || !"doc".equals(doc.get("type"))) {
      throw invalid();
    }
    int[] size = {0, 0};
    walk(doc, 0, size);
    if (requireText && size[1] == 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Write the article before submitting");
    }
  }

  private void walk(Object value, int depth, int[] size) {
    if (depth > 16 || ++size[0] > 5000 || !(value instanceof Map<?, ?> node)) {
      throw invalid();
    }
    String type = String.valueOf(node.get("type"));
    if (!TYPES.contains(type) || ("doc".equals(type) && depth != 0)) {
      throw invalid();
    }
    if (!Set.of("type", "content", "text", "marks", "attrs").containsAll(node.keySet())) {
      throw invalid();
    }
    Object attrsValue = node.get("attrs");
    if (attrsValue != null) {
      if (!(attrsValue instanceof Map<?, ?> attrs)) {
        throw invalid();
      }
      Set<String> allowed =
          "heading".equals(type)
              ? Set.of("level", "spacing")
              : "paragraph".equals(type)
                  ? Set.of("spacing")
                  : "orderedList".equals(type) ? Set.of("start", "type") : Set.of();
      if (!allowed.containsAll(attrs.keySet())) {
        throw invalid();
      }
      if (attrs.get("spacing") != null
          && !Set.of("compact", "normal", "spacious").contains(attrs.get("spacing"))) {
        throw invalid();
      }
      if ("heading".equals(type)
          && !(attrs.get("level") instanceof Integer level && (level == 2 || level == 3))) {
        throw invalid();
      }
      if (attrs.get("start") != null
          && (!(attrs.get("start") instanceof Number n)
              || n.intValue() < 1
              || n.intValue() > 10000)) {
        throw invalid();
      }
      if (attrs.get("type") != null
          && !Set.of("1", "a", "A", "i", "I").contains(attrs.get("type"))) {
        throw invalid();
      }
    }
    if ("heading".equals(type) && !(attrsValue instanceof Map<?, ?>)) {
      throw invalid();
    }
    Object text = node.get("text");
    if ("text".equals(type)) {
      if (!(text instanceof String s) || s.length() > 50000) {
        throw invalid();
      }
      size[1] += ((String) text).trim().length();
      if (size[1] > 200000 || node.get("content") != null) {
        throw invalid();
      }
    } else if (text != null) {
      throw invalid();
    }
    if (node.get("marks") != null) {
      if (!"text".equals(type)
          || !(node.get("marks") instanceof List<?> marks)
          || marks.size() > 5) {
        throw invalid();
      }
      for (Object mark : marks) {
        if (!(mark instanceof Map<?, ?> m)
            || !MARKS.contains(String.valueOf(m.get("type")))
            || !Set.of("type", "attrs").containsAll(m.keySet())) {
          throw invalid();
        }
        if ("link".equals(m.get("type"))) {
          if (!(m.get("attrs") instanceof Map<?, ?> a)
              || !Set.of("href", "target", "rel", "class").containsAll(a.keySet())
              || !safeLink(a.get("href"))) {
            throw invalid();
          }
        } else if (m.get("attrs") != null
            && !(m.get("attrs") instanceof Map<?, ?> a && a.isEmpty())) {
          throw invalid();
        }
      }
    }
    if (node.get("content") != null) {
      if (!(node.get("content") instanceof List<?> children)
          || Set.of("hardBreak", "horizontalRule", "text").contains(type)) {
        throw invalid();
      }
      for (Object child : children) {
        if (!(child instanceof Map<?, ?> c)) {
          throw invalid();
        }
        String ct = String.valueOf(c.get("type"));
        boolean inline = Set.of("text", "hardBreak").contains(ct);
        if (Set.of("paragraph", "heading").contains(type) != inline) {
          throw invalid();
        }
        if (Set.of("bulletList", "orderedList").contains(type) && !"listItem".equals(ct)) {
          throw invalid();
        }
        if ("listItem".equals(ct) && !Set.of("bulletList", "orderedList").contains(type)) {
          throw invalid();
        }
        walk(child, depth + 1, size);
      }
    }
  }

  public boolean safeLink(Object value) {
    if (!(value instanceof String s) || s.length() > 2000 || s.chars().anyMatch(c -> c < 32)) {
      return false;
    }
    try {
      var uri = URI.create(s);
      if (uri.getScheme() == null) {
        return false;
      }
      String scheme = uri.getScheme().toLowerCase(java.util.Locale.ROOT);
      return Set.of("https", "http", "mailto").contains(scheme)
          && ("mailto".equals(scheme) || uri.getHost() != null);
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private ResponseStatusException invalid() {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported article formatting");
  }
}
