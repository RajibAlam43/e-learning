package com.gii.api.service.content;

import com.gii.api.service.storage.AssetUrlService;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AboutContentService {
  private final ArticleDocumentService documents;
  private final AssetUrlService assets;

  public Map<String, Object> validate(Object value) {
    if (!(value instanceof Map<?, ?> input)
        || !Set.of("title", "titleEn", "body", "bodyEn", "imageUrl", "imageObjectKey")
            .containsAll(input.keySet())) {
      throw invalid();
    }
    Map<String, Object> result = new HashMap<>();
    for (String key : new String[] {"title", "titleEn"}) {
      Object text = input.get(key);
      if (text != null && (!(text instanceof String s) || s.length() > 250)) {
        throw invalid();
      }
      result.put(key, text);
    }
    for (String key : new String[] {"body", "bodyEn"}) {
      Object doc = input.get(key);
      if (doc != null) {
        if (!(doc instanceof Map<?, ?> map)) {
          throw invalid();
        }
        Map<String, Object> document = new HashMap<>();
        for (var entry : map.entrySet()) {
          if (!(entry.getKey() instanceof String name)) {
            throw invalid();
          }
          document.put(name, entry.getValue());
        }
        documents.validate(document, false);
        result.put(key, document);
      }
    }
    Object keyValue = input.get("imageObjectKey");
    if (keyValue != null && !(keyValue instanceof String)) {
      throw invalid();
    }
    String key = assets.normalizeThumbnailKey((String) keyValue, "articles");
    result.put("imageObjectKey", key);
    result.put("imageUrl", assets.publicUrl(key));
    return result;
  }

  private ResponseStatusException invalid() {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid About Us content");
  }
}
