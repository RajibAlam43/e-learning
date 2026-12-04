package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class AdminFaqSettingsApiIt extends AbstractAdminApiIntegrationTest {
  @Autowired MockMvc mvc;

  @Test
  void adminSavesOrderedQuestionsAndOnlyVisibleItemsArePublished() throws Exception {
    var auth = adminAuth(UUID.randomUUID());
    mvc.perform(
            put("/admin/settings/site.faq")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"isPublic":true,"value":{"items":[
                      {"id":"hidden","question":"Hidden question","answer":"Hidden answer","visible":false},
                      {"id":"visible","question":"বাংলা প্রশ্ন","answer":"বাংলা উত্তর","questionEn":"Visible question","answerEn":"Visible answer","visible":true}
                    ]}}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.value.items.length()").value(2))
        .andExpect(jsonPath("$.value.items[0].id").value("hidden"));
    String published =
        mvc.perform(get("/public/settings"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(published)
        .contains("Visible question")
        .doesNotContain("Hidden question", "Hidden answer");
    // An explicitly empty list hides the section, rather than restoring defaults.
    mvc.perform(
            put("/admin/settings/site.faq")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isPublic\":true,\"value\":{\"items\":[]}}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.value.items.length()").value(0));
  }

  @Test
  void invalidFaqContentIsRejectedAndStudentsCannotEditIt() throws Exception {
    mvc.perform(
            put("/admin/settings/site.faq")
                .with(authentication(adminAuth(UUID.randomUUID())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"isPublic":true,"value":{"items":[{"id":"missing-answer","question":"Question","visible":true}]}}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("FAQ answer is required"));
    mvc.perform(
            put("/admin/settings/site.faq")
                .with(
                    authentication(
                        new org.springframework.security.authentication
                            .UsernamePasswordAuthenticationToken(
                            UUID.randomUUID(),
                            null,
                            java.util.List.of(
                                new org.springframework.security.core.authority
                                    .SimpleGrantedAuthority("ROLE_STUDENT")))))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isPublic\":true,\"value\":{\"items\":[]}}"))
        .andExpect(status().isForbidden());
  }
}
