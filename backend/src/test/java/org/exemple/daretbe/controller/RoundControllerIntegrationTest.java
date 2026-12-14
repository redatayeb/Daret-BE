package org.exemple.daretbe.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
class RoundControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void startGroupFlow_generatesRoundsAndLocksMembership() throws Exception {
        String organizerToken = registerUser("Org Start", "org.start@example.com");
        String memberToken = registerUser("Member Start", "mem.start@example.com");
        String outsiderToken = registerUser("Late Joiner", "late.joiner@example.com");

        LocalDate startDate = LocalDate.now().plusDays(1);
        MvcResult createResult = mockMvc.perform(post("/api/v1/groups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Marrakech Circle",
                                  "monthlyAmount": 750.00,
                                  "maxMembers": 4,
                                  "startDate": "%s"
                                }
                                """.formatted(startDate)))
                .andExpect(status().isCreated())
                .andReturn();

        String createBody = createResult.getResponse().getContentAsString();
        Number groupId = JsonPath.read(createBody, "$.id");
        String inviteCode = JsonPath.read(createBody, "$.inviteCode");

        mockMvc.perform(post("/api/v1/groups/join")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "inviteCode": "%s" }
                                """.formatted(inviteCode)))
                .andExpect(status().isOk());

        MvcResult membersResult = mockMvc.perform(get("/api/v1/groups/{id}/members", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn();

        String membersBody = membersResult.getResponse().getContentAsString();
        Number firstMemberId = JsonPath.read(membersBody, "$[0].id");
        Number secondMemberId = JsonPath.read(membersBody, "$[1].id");

        mockMvc.perform(post("/api/v1/groups/{id}/start", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "payoutOrder": "RANDOM" }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/groups/{id}/start", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "payoutOrder": "MANUAL",
                                  "memberIds": [%d, %d]
                                }
                                """.formatted(secondMemberId.longValue(), firstMemberId.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].roundNumber").value(1))
                .andExpect(jsonPath("$[0].status").value("CURRENT"))
                .andExpect(jsonPath("$[0].expectedAmount").value(1500.00))
                .andExpect(jsonPath("$[1].roundNumber").value(2))
                .andExpect(jsonPath("$[1].status").value("UPCOMING"));

        mockMvc.perform(get("/api/v1/groups/{id}/rounds/current", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roundNumber").value(1));

        mockMvc.perform(post("/api/v1/groups/{id}/start", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "payoutOrder": "RANDOM" }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/groups/join")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "inviteCode": "%s" }
                                """.formatted(inviteCode)))
                .andExpect(status().isConflict());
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
