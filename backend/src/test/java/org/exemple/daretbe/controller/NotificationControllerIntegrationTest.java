package org.exemple.daretbe.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.exemple.daretbe.repository.NotificationRepository;
import org.exemple.daretbe.service.NotificationReminderJob;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class NotificationControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationReminderJob reminderJob;

    @Test
    void declareAndConfirm_createsNotificationsForOrganizerAndMember() throws Exception {
        String organizerToken = registerUser("Org Notif", "org.notif@example.com");
        String memberToken = registerUser("Mem Notif", "mem.notif@example.com");

        MvcResult createResult = mockMvc.perform(post("/api/v1/groups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Agadir Daret",
                                  "monthlyAmount": 400.00,
                                  "maxMembers": 2,
                                  "startDate": "%s"
                                }
                                """.formatted(LocalDate.now().plusDays(3))))
                .andExpect(status().isCreated())
                .andReturn();

        Number groupId = JsonPath.read(createResult.getResponse().getContentAsString(), "$.id");
        String inviteCode = JsonPath.read(createResult.getResponse().getContentAsString(), "$.inviteCode");

        mockMvc.perform(post("/api/v1/groups/join")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "inviteCode": "%s" }
                                """.formatted(inviteCode)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/groups/{id}/start", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "payoutOrder": "RANDOM" }
                                """))
                .andExpect(status().isOk());

        MvcResult myContribs = mockMvc.perform(get("/api/v1/groups/{id}/me/contributions", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andReturn();

        Number contribId = JsonPath.read(myContribs.getResponse().getContentAsString(), "$[0].id");

        mockMvc.perform(post("/api/v1/contributions/{id}/declare", contribId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk());

        // Async listener notifies organizer
        Awaitility.await().atMost(5, TimeUnit.SECONDS).untilAsserted(() ->
                mockMvc.perform(get("/api/v1/notifications/unread-count")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.count").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2))));

        mockMvc.perform(post("/api/v1/contributions/{id}/confirm", contribId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk());

        // Async listener notifies member
        Awaitility.await().atMost(5, TimeUnit.SECONDS).untilAsserted(() ->
                mockMvc.perform(get("/api/v1/notifications?unreadOnly=true")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.content[0].type").value("PAYMENT_CONFIRMED")));

        // Running reminder job twice is idempotent
        long before = notificationRepository.count();
        reminderJob.sendDailyReminders();
        long afterFirst = notificationRepository.count();
        reminderJob.sendDailyReminders();
        long afterSecond = notificationRepository.count();
        assertThat(afterFirst).isGreaterThanOrEqualTo(before);
        assertThat(afterSecond).isEqualTo(afterFirst);
    }

    private String registerUser(String fullName, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "%s",
                                  "email": "%s",
                                  "password": "Password123!"
                                }
                                """.formatted(fullName, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
