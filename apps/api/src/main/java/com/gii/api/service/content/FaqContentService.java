package com.gii.api.service.content;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Public FAQ content is plain text; item order and visibility are editorial choices. */
@Service
public class FaqContentService {
  public Map<String, Object> validate(Object value) {
    if (!(value instanceof Map<?, ?> map)
        || !(map.get("items") instanceof List<?> rows)
        || rows.size() > 50) {
      throw bad("Provide at most 50 FAQ questions in an items list");
    }
    var ids = new HashSet<String>();
    var result = new ArrayList<Map<String, Object>>();
    for (var row : rows) {
      if (!(row instanceof Map<?, ?> item)) {
        throw bad("Each FAQ item must contain a question and answer");
      }
      String id = text(item, "id", 80, true);
      if (!id.matches("[a-zA-Z0-9_-]+") || !ids.add(id)) {
        throw bad("Each FAQ item needs a distinct valid ID");
      }
      if (!(item.get("visible") instanceof Boolean visible)) {
        throw bad("Choose whether each FAQ is visible");
      }
      result.add(
          Map.of(
              "id", id,
              "question", text(item, "question", 500, true),
              "answer", text(item, "answer", 10000, true),
              "questionEn", text(item, "questionEn", 500, false),
              "answerEn", text(item, "answerEn", 10000, false),
              "visible", visible));
    }
    return Map.of("items", result);
  }

  public Map<String, Object> publicValue(Object value) {
    if (!(value instanceof Map<?, ?> map) || !(map.get("items") instanceof List<?> rows)) {
      return Map.of("items", List.of());
    }
    return Map.of(
        "items",
        rows.stream()
            .filter(
                row -> row instanceof Map<?, ?> item && Boolean.TRUE.equals(item.get("visible")))
            .toList());
  }

  private String text(Map<?, ?> item, String key, int limit, boolean required) {
    Object raw = item.get(key);
    if (raw != null && !(raw instanceof String)) {
      throw bad("FAQ " + key + " must be text");
    }
    String value = raw == null ? "" : ((String) raw).trim();
    if ((required && value.isBlank()) || value.length() > limit) {
      throw bad("FAQ " + key + " is " + (value.isBlank() ? "required" : "too long"));
    }
    return value;
  }

  private ResponseStatusException bad(String message) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }
}
