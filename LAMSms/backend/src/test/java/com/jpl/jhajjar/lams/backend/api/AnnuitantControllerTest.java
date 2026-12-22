package com.jpl.jhajjar.lams.backend.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=")
@AutoConfigureMockMvc
class AnnuitantControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void annuitantEndpointsRejectRequestsWithoutAnAuthenticatedPrincipal() throws Exception {
        mockMvc.perform(get("/api/v1/annuitants/reference/phases"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void annuitantEndpointsReportUnavailableDatabaseWithoutInventingFallbackData() throws Exception {
        mockMvc.perform(get("/api/v1/annuitants/reference/phases")        .with(user("4321").roles("EMPLOYEE")))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void createValidatesRequestBeforeAttemptingDatabaseWork() throws Exception {
        mockMvc.perform(post("/api/v1/annuitants")
                        .with(user("4321").roles("EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
