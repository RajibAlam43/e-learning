package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.common.entity.user.User;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@TestPropertySource(
    properties = {
      "assets.base-url=https://assets.example.test",
      "storage.r2.account-id=test-account",
      "storage.r2.access-key-id=test-access",
      "storage.r2.secret-access-key=test-secret",
      "storage.r2.bucket=test-bucket",
      "storage.r2.public-bucket=test-public-bucket"
    })
class BlogEditorialApiIt extends AbstractAdminApiIntegrationTest {
  @Autowired MockMvc mvc;
  private final ObjectMapper json = new ObjectMapper();

  private UsernamePasswordAuthenticationToken auth(User user, String role) {
    return new UsernamePasswordAuthenticationToken(
        user.getId(), null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
  }

  private Map<String, Object> document(String text) {
    return Map.of(
        "type",
        "doc",
        "content",
        List.of(
            Map.of(
                "type",
                "paragraph",
                "attrs",
                Map.of("spacing", "spacious"),
                "content",
                List.of(
                    Map.of(
                        "type", "text", "text", text, "marks", List.of(Map.of("type", "bold")))))));
  }

  private Map<String, Object> draft(String slug) {
    var body = new HashMap<String, Object>();
    body.put("title", "বাংলা প্রবন্ধ");
    body.put("titleEn", "English article");
    body.put("slug", slug);
    body.put("body", document("বাংলা লেখা"));
    body.put("bodyEn", document("English article body"));
    body.put("coverObjectKey", "thumbnails/articles/cover-1234abcd.png");
    body.put("authorName", "Guest Author");
    body.put("topicTag", "Arabic learning");
    return body;
  }

  private JsonNode response(ResultActions r) throws Exception {
    return json.readTree(
        r.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
  }

  private JsonNode create(User user, String role, String slug) throws Exception {
    return response(
        mvc.perform(
            post("/editor/blogs")
                .with(authentication(auth(user, role)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(draft(slug)))));
  }

  private ResultActions action(JsonNode p, User user, String role, String action, String note)
      throws Exception {
    return mvc.perform(
        post("/editor/blogs/" + p.path("id").asText() + "/" + action)
            .with(authentication(auth(user, role)))
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                json.writeValueAsString(
                    Map.of("revision", p.path("revision").asLong(), "note", note))));
  }

  @Test
  void teacherDraftIsPrivateAndOtherTeachersCannotEditIt() throws Exception {
    var teacher = user("Teacher", "blog-teacher@test.example");
    var other = user("Other", "blog-other@test.example");
    var p = create(teacher, "INSTRUCTOR", "teacher-draft");
    mvc.perform(get("/public/blogs/teacher-draft")).andExpect(status().isNotFound());
    mvc.perform(
            get("/editor/blogs/" + p.path("id").asText())
                .with(authentication(auth(other, "INSTRUCTOR"))))
        .andExpect(status().isForbidden());
    mvc.perform(get("/editor/blogs").with(authentication(auth(other, "INSTRUCTOR"))))
        .andExpect(jsonPath("$.totalElements").value(0));
    mvc.perform(
            post("/editor/blogs")
                .with(authentication(auth(other, "STUDENT")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(draft("student"))))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminAuthorsNeedAnotherAdminAndTeachersCannotApprove() throws Exception {
    var author = user("Admin author", "blog-author@test.example");
    var reviewer = user("Reviewer", "blog-reviewer@test.example");
    var p =
        response(action(create(author, "ADMIN", "admin-article"), author, "ADMIN", "submit", ""));
    action(p, author, "ADMIN", "approve", "").andExpect(status().isForbidden());
    action(p, reviewer, "INSTRUCTOR", "approve", "").andExpect(status().isForbidden());
    var published = response(action(p, reviewer, "ADMIN", "approve", "Approved"));
    assertThat(published.path("status").asText()).isEqualTo("PUBLISHED");
    mvc.perform(get("/public/blogs/admin-article").header("Accept-Language", "en"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("English article"))
        .andExpect(jsonPath("$.authorName").value("Guest Author"))
        .andExpect(jsonPath("$.topicTag").value("Arabic learning"))
        .andExpect(jsonPath("$.coverObjectKey").isEmpty())
        .andExpect(jsonPath("$.updatedAt").isNotEmpty());
  }

  @Test
  void editUnpublishesAndOldRevisionCannotBeApproved() throws Exception {
    var author = user("Teacher", "blog-revision@test.example");
    var reviewer = user("Reviewer", "blog-approval@test.example");
    var submitted =
        response(
            action(
                create(author, "INSTRUCTOR", "edited-post"), author, "INSTRUCTOR", "submit", ""));
    var published = response(action(submitted, reviewer, "ADMIN", "approve", ""));
    var update = draft("edited-post");
    update.put("revision", published.path("revision").asLong());
    var edited =
        response(
            mvc.perform(
                put("/editor/blogs/" + published.path("id").asText())
                    .with(authentication(auth(author, "INSTRUCTOR")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(update))));
    assertThat(edited.path("status").asText()).isEqualTo("DRAFT");
    mvc.perform(get("/public/blogs/edited-post")).andExpect(status().isNotFound());
    action(submitted, reviewer, "ADMIN", "approve", "").andExpect(status().isConflict());
    mvc.perform(get("/public/blogs")).andExpect(jsonPath("$.totalElements").value(0));
  }

  @Test
  void adminWhoEditsOrSubmitsCannotApprove() throws Exception {
    var teacher = user("Teacher", "blog-e@test.example");
    var editor = user("Editor", "blog-f@test.example");
    var reviewer = user("Reviewer", "blog-g@test.example");
    var p = create(teacher, "INSTRUCTOR", "editor-check");
    var body = draft("editor-check");
    body.put("revision", p.path("revision").asLong());
    var edit =
        response(
            mvc.perform(
                put("/editor/blogs/" + p.path("id").asText())
                    .with(authentication(auth(editor, "ADMIN")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body))));
    var submitted = response(action(edit, teacher, "INSTRUCTOR", "submit", ""));
    action(submitted, editor, "ADMIN", "approve", "").andExpect(status().isForbidden());
    response(action(submitted, reviewer, "SUPER_ADMIN", "approve", ""));
  }

  @Test
  void reviewerCanRequestChangesAndAuthorCanResubmit() throws Exception {
    var teacher = user("Teacher", "blog-h@test.example");
    var reviewer = user("Reviewer", "blog-i@test.example");
    var p =
        response(
            action(create(teacher, "TEACHER", "needs-changes"), teacher, "TEACHER", "submit", ""));
    action(p, reviewer, "ADMIN", "request-changes", "").andExpect(status().isBadRequest());
    var returned = response(action(p, reviewer, "ADMIN", "request-changes", "Please add a source"));
    assertThat(returned.path("reviewNote").asText()).isEqualTo("Please add a source");
    var resubmitted = response(action(returned, teacher, "TEACHER", "submit", ""));
    assertThat(resubmitted.path("status").asText()).isEqualTo("PENDING_REVIEW");
  }

  @Test
  void unsupportedFormattingAndUnsafeLinksAreRejected() throws Exception {
    var teacher = user("Teacher", "blog-j@test.example");
    var body = draft("unsafe");
    body.put(
        "body",
        Map.of("type", "doc", "content", List.of(Map.of("type", "script", "text", "alert(1)"))));
    mvc.perform(
            post("/editor/blogs")
                .with(authentication(auth(teacher, "INSTRUCTOR")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isBadRequest());
    body.put(
        "body",
        Map.of(
            "type",
            "doc",
            "content",
            List.of(
                Map.of(
                    "type",
                    "paragraph",
                    "content",
                    List.of(
                        Map.of(
                            "type",
                            "text",
                            "text",
                            "Link",
                            "marks",
                            List.of(
                                Map.of(
                                    "type",
                                    "link",
                                    "attrs",
                                    Map.of("href", "javascript:alert(1)")))))))));
    mvc.perform(
            post("/editor/blogs")
                .with(authentication(auth(teacher, "INSTRUCTOR")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void duplicateSlugsCannotOverwriteAnotherArticle() throws Exception {
    var teacher = user("Teacher", "blog-k@test.example");
    create(teacher, "INSTRUCTOR", "same-url");
    mvc.perform(
            post("/editor/blogs")
                .with(authentication(auth(teacher, "INSTRUCTOR")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(draft("same-url"))))
        .andExpect(status().isConflict());
  }

  @Test
  void schemaDocumentsEditorialWorkflow() throws Exception {
    var body =
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/editor/blogs'].post").exists())
            .andReturn()
            .getResponse()
            .getContentAsString();
    var path = java.nio.file.Path.of("build/openapi/blog.json");
    java.nio.file.Files.createDirectories(path.getParent());
    java.nio.file.Files.writeString(path, body);
  }

  @Test
  void aboutUsUsesTheSameValidatedArticleFormat() throws Exception {
    var admin = user("Admin", "about-content@test.example");
    var content =
        Map.of(
            "value",
            Map.of("title", "About Us", "body", document("Institute story")),
            "isPublic",
            true);
    mvc.perform(
            put("/admin/settings/site.about")
                .with(authentication(auth(admin, "ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(content)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.value.body.content[0].attrs.spacing").value("spacious"));
    var invalid = Map.of("value", Map.of("body", Map.of("type", "script")), "isPublic", true);
    mvc.perform(
            put("/admin/settings/site.about")
                .with(authentication(auth(admin, "ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(invalid)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void banglaOnlyArticlesFallbackInEnglishAndNeedIndependentApproval() throws Exception {
    var author = user("Author", "blog-bn@test.example");
    var reviewer = user("Reviewer", "blog-bn-review@test.example");
    var data = draft("bangla-only");
    data.remove("bodyEn");
    data.remove("titleEn");
    var post =
        response(
            mvc.perform(
                post("/editor/blogs")
                    .with(authentication(auth(author, "INSTRUCTOR")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(data))));
    var submitted = response(action(post, author, "INSTRUCTOR", "submit", ""));
    response(action(submitted, reviewer, "ADMIN", "approve", ""));
    mvc.perform(get("/public/blogs/bangla-only").header("Accept-Language", "en"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("বাংলা প্রবন্ধ"));
  }

  @Test
  void teachersCanUploadOnlyPublicArticleCoversThroughTheBlogEndpoint() throws Exception {
    final var teacher = user("Teacher", "blog-cover@test.example");
    var upload = new HashMap<String, Object>();
    upload.put("ownerType", "ARTICLE");
    upload.put("filename", "article.webp");
    upload.put("contentType", "image/webp");
    upload.put("sizeBytes", 1024);
    mvc.perform(
            post("/editor/blogs/cover-upload")
                .with(authentication(auth(teacher, "INSTRUCTOR")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(upload)))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.publicUrl")
                .value(
                    org.hamcrest.Matchers.startsWith(
                        "https://assets.example.test/thumbnails/articles/")))
        .andExpect(
            jsonPath("$.uploadUrl")
                .value(
                    org.hamcrest.Matchers.containsString(
                        "test-public-bucket/thumbnails/articles/")));
    upload.put("ownerType", "COURSE");
    mvc.perform(
            post("/editor/blogs/cover-upload")
                .with(authentication(auth(teacher, "INSTRUCTOR")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(upload)))
        .andExpect(status().isBadRequest());
  }
}
