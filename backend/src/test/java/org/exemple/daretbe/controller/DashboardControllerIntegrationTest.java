package org.exemple.daretbe.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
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
class DashboardControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void getDashboard_countsOnlyConfirmedAndStaysConsistentAcrossWidgets() throws Exception {
        String organizerToken = registerUser("Org Dash", "org.dash@example.com");
        String memberToken = registerUser("Mem Dash", "mem.dash@example.com");

        // New user with no groups
        mockMvc.perform(get("/api/v1/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupsCount").value(0))
                .andExpect(jsonPath("$.totalSaved").value(0.00))
                .andExpect(jsonPath("$.groups", hasSize(0)))
                .andExpect(jsonPath("$.nextPayment").value(nullValue()));

        MvcResult createResult = mockMvc.perform(post("/api/v1/groups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Fes Daret",
                                  "monthlyAmount": 500.00,
                                  "maxMembers": 2,
                                  "startDate": "%s"
                                }
                                """.formatted(LocalDate.now())))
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

        Number round1ContribId = JsonPath.read(myContribs.getResponse().getContentAsString(), "$[0].id");

        // Declare without confirming -> must NOT count in totalSaved or collectedAmount
        mockMvc.perform(post("/api/v1/contributions/{id}/declare", round1ContribId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupsCount").value(1))
                .andExpect(jsonPath("$.totalSaved").value(0.00))
                .andExpect(jsonPath("$.thisMonth.amount").value(0.00))
                .andExpect(jsonPath("$.groups[0].collectedAmount").value(0.00))
                .andExpect(jsonPath("$.nextPayment").isNotEmpty());

        // Confirm -> now totalSaved, thisMonth.amount and groups[0].collectedAmount all reflect 500.00
        mockMvc.perform(post("/api/v1/contributions/{id}/confirm", round1ContribId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSaved").value(500.00))
                .andExpect(jsonPath("$.thisMonth.amount").value(500.00))
                .andExpect(jsonPath("$.thisMonth.changePercent").value(nullValue()))
                .andExpect(jsonPath("$.groups[0].collectedAmount").value(500.00))
                .andExpect(jsonPath("$.groups[0].potAmount").value(1000.00))
                .andExpect(jsonPath("$.progress.confirmedAmount").value(500.00))
                .andExpect(jsonPath("$.progress.expectedAmount").value(1000.00))
                .andExpect(jsonPath("$.progress.percent").value(50))
                .andExpect(jsonPath("$.nextPayment").value(nullValue()))
                .andExpect(jsonPath("$.nextPayout").isNotEmpty())
                .andExpect(jsonPath("$.recentTransactions", hasSize(1)))
                .andExpect(jsonPath("$.recentTransactions[0].direction").value("OUT"));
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
