package org.exemple.daretbe.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
class GroupControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void groupLifecycle_requiresAuthAndPersistsInPostgres() throws Exception {
        mockMvc.perform(get("/api/v1/groups"))
                .andExpect(status().isUnauthorized());

        String registerPayload = """
                {
                  "fullName": "Youssef Bennani",
                  "email": "youssef@example.com",
                  "password": "Password123!",
                  "phone": "+212600000001"
                }
                """;

        MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.email").value("youssef@example.com"))
                .andReturn();

        String token = JsonPath.read(
                registerResult.getResponse().getContentAsString(), "$.accessToken");

        String createGroupPayload = """
                {
                  "name": "Casablanca Friends Daret",
                  "description": "1000 MAD monthly pot",
                  "monthlyAmount": 1000.00,
                  "maxMembers": 5,
                  "startDate": "2027-01-01"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/groups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createGroupPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Casablanca Friends Daret"))
                .andExpect(jsonPath("$.monthlyAmount").value(1000.00))
                .andExpect(jsonPath("$.maxMembers").value(5))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();

        Number groupId = JsonPath.read(
                createResult.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(get("/api/v1/groups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(groupId.longValue()));

        mockMvc.perform(get("/api/v1/groups/{id}", groupId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Casablanca Friends Daret"));

        mockMvc.perform(get("/api/v1/groups/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }
}
