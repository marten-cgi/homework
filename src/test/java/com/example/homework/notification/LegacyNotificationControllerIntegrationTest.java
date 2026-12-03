package com.example.homework.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(locations = {"classpath:applicationContext.xml"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class LegacyNotificationControllerIntegrationTest {

  @Autowired
  private LegacyNotificationEngine engine;

  @Test
  public void sendNotificationAndVerifyResponseHistoryAndLatest() throws Exception {
    MockMvc mvc = standaloneSetup(new LegacyNotificationController(engine)).build();
    ObjectMapper mapper = new ObjectMapper();
    MvcResult send = mvc.perform(post("/api/legacy/notifications/send")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"type\":\"EMAIL\",\"target\":\"buyer@example.com\",\"payload\":\"hello\"}"))
        .andReturn();

    assertThat(send.getResponse().getStatus()).isEqualTo(200);
    JsonNode sent = mapper.readTree(send.getResponse().getContentAsString());
    assertThat(sent.get("type").asText()).isEqualTo("EMAIL");
    assertThat(sent.get("target").asText()).isEqualTo("buyer@example.com");
    assertThat(sent.get("payload").asText()).isEqualTo("hello");
    assertThat(sent.get("status").asText()).isEqualTo("S");

    MvcResult history = mvc.perform(get("/api/legacy/notifications/history")).andReturn();
    assertThat(history.getResponse().getStatus()).isEqualTo(200);
    JsonNode entries = mapper.readTree(history.getResponse().getContentAsString());
    assertThat(entries.size()).isEqualTo(1);
    assertThat(entries.get(0).get("id").asLong()).isEqualTo(sent.get("id").asLong());

    MvcResult latest = mvc.perform(get("/api/legacy/notifications/latest")).andReturn();
    assertThat(latest.getResponse().getStatus()).isEqualTo(200);
    JsonNode latestEntry = mapper.readTree(latest.getResponse().getContentAsString());
    assertThat(latestEntry.get("id").asLong()).isEqualTo(sent.get("id").asLong());
  }
}
