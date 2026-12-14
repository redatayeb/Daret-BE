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
class ContributionControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void declareConfirmAndCloseRoundFlow_completesGroupOnLastRound() throws Exception {
        String organizerToken = registerUser("Org Contrib", "org.contrib@example.com");
        String memberToken = registerUser("Mem Contrib", "mem.contrib@example.com");

        MvcResult createResult = mockMvc.perform(post("/api/v1/groups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Tangier Circle",
                                  "monthlyAmount": 500.00,
                                  "maxMembers": 2,
                                  "startDate": "%s"
                                }
                                """.formatted(LocalDate.now())))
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

        MvcResult startResult = mockMvc.perform(post("/api/v1/groups/{id}/start", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "payoutOrder": "RANDOM" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn();

        Number round1Id = JsonPath.read(startResult.getResponse().getContentAsString(), "$[0].id");
        Number round2Id = JsonPath.read(startResult.getResponse().getContentAsString(), "$[1].id");

        MvcResult myContribs = mockMvc.perform(get("/api/v1/groups/{id}/me/contributions", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn();

        Number memRound1ContribId = JsonPath.read(myContribs.getResponse().getContentAsString(), "$[0].id");

        mockMvc.perform(post("/api/v1/contributions/{id}/declare", memRound1ContribId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "note": "Sent via CIH" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLARED"));

        // Closing before all confirmed must fail with 409
        mockMvc.perform(post("/api/v1/rounds/{id}/close", round1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isConflict());

        // Confirm all contributions in round 1
        MvcResult round1Contribs = mockMvc.perform(get("/api/v1/rounds/{roundId}/contributions", round1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn();

        Number c1 = JsonPath.read(round1Contribs.getResponse().getContentAsString(), "$[0].id");
        Number c2 = JsonPath.read(round1Contribs.getResponse().getContentAsString(), "$[1].id");

        mockMvc.perform(post("/api/v1/contributions/{id}/confirm", c1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/api/v1/contributions/{id}/confirm", c2)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // Close round 1 -> advances round 2 to CURRENT
        mockMvc.perform(post("/api/v1/rounds/{id}/close", round1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // Double close fails with 409
        mockMvc.perform(post("/api/v1/rounds/{id}/close", round1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isConflict());

        // Current round is now round 2
        mockMvc.perform(get("/api/v1/groups/{id}/rounds/current", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(round2Id.longValue()));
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
