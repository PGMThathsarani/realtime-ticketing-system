package com.ticketing.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SimulationControllerTest {

    @Autowired
    private MockMvc mvc;

    @AfterEach
    void cleanUp() throws Exception {
        mvc.perform(post("/api/simulation/reset"));
    }

    @Test
    void fullSession_runsToCompletionAndSavesSales() throws Exception {
        String config = """
                {"eventName":"Test Gig","ticketPrice":1500,"totalTickets":30,"maxTicketCapacity":5,
                 "releaseIntervalMs":5,"purchaseIntervalMs":5,"vendorCount":2,"customerCount":4}
                """;
        mvc.perform(put("/api/config").contentType(MediaType.APPLICATION_JSON).content(config))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventName").value("Test Gig"));

        mvc.perform(post("/api/simulation/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("RUNNING"));

        // starting twice is not allowed
        mvc.perform(post("/api/simulation/start")).andExpect(status().isConflict());

        long deadline = System.currentTimeMillis() + 10_000;
        String state;
        do {
            Thread.sleep(100);
            state = com.jayway.jsonpath.JsonPath.read(
                    mvc.perform(get("/api/simulation/status")).andReturn().getResponse().getContentAsString(),
                    "$.state");
        } while (!"COMPLETED".equals(state) && System.currentTimeMillis() < deadline);

        mvc.perform(get("/api/simulation/status"))
                .andExpect(jsonPath("$.state").value("COMPLETED"))
                .andExpect(jsonPath("$.sold").value(30))
                .andExpect(jsonPath("$.available").value(0));

        mvc.perform(get("/api/tickets/recent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20));
    }

    @Test
    void invalidConfig_isRejected() throws Exception {
        String bad = """
                {"eventName":"","ticketPrice":100,"totalTickets":10,"maxTicketCapacity":50,
                 "releaseIntervalMs":100,"purchaseIntervalMs":100,"vendorCount":0,"customerCount":1}
                """;
        mvc.perform(put("/api/config").contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid configuration"));
    }

    @Test
    void stopWithoutRunningSession_returnsConflict() throws Exception {
        mvc.perform(post("/api/simulation/stop")).andExpect(status().isConflict());
    }
}
