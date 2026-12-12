package com.ticketing.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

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

    private String adminToken;

    @BeforeEach
    void loginAdmin() throws Exception {
        adminToken = login("admin", "admin123");
    }

    @AfterEach
    void cleanUp() throws Exception {
        mvc.perform(post("/api/simulation/reset").header("Authorization", bearer(adminToken)));
    }

    // ------------------------------------------------------------ auth

    @Test
    void requestsWithoutLogin_areRejected() throws Exception {
        mvc.perform(get("/api/simulation/status")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/simulation/start")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPassword_isRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotUseAdminEndpoints() throws Exception {
        String customer = register("CUSTOMER");
        mvc.perform(post("/api/simulation/start").header("Authorization", bearer(customer)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").header("Authorization", bearer(customer)))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotRegisterAsAdmin() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("sneaky" + shortId(), "ADMIN")))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------ sale

    @Test
    void fullSession_runsToCompletionAndSavesSales() throws Exception {
        saveConfig(30, 5, 2, 4);

        mvc.perform(post("/api/simulation/start").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("RUNNING"));

        mvc.perform(post("/api/simulation/start").header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict());

        waitForState("COMPLETED");

        mvc.perform(get("/api/simulation/status").header("Authorization", bearer(adminToken)))
                .andExpect(jsonPath("$.sold").value(30))
                .andExpect(jsonPath("$.available").value(0));

        mvc.perform(get("/api/tickets/recent").header("Authorization", bearer(adminToken)))
                .andExpect(jsonPath("$.length()").value(20));
    }

    @Test
    void realVendorAndCustomer_canReleaseAndBuy() throws Exception {
        saveConfig(2, 2, 0, 0); // no simulated threads, only real users
        String vendor = register("VENDOR");
        String customer = register("CUSTOMER");

        // sales not open yet
        mvc.perform(post("/api/customer/purchase").header("Authorization", bearer(customer)))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/simulation/start").header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());

        // empty pool
        mvc.perform(post("/api/customer/purchase").header("Authorization", bearer(customer)))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/vendor/release").header("Authorization", bearer(vendor)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/vendor/release").header("Authorization", bearer(vendor)))
                .andExpect(status().isOk());
        // all tickets released
        mvc.perform(post("/api/vendor/release").header("Authorization", bearer(vendor)))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/customer/purchase").header("Authorization", bearer(customer)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/customer/purchase").header("Authorization", bearer(customer)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/customer/my-tickets").header("Authorization", bearer(customer)))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/vendor/my-tickets").header("Authorization", bearer(vendor)))
                .andExpect(jsonPath("$.released").value(2))
                .andExpect(jsonPath("$.soldCount").value(2));

        mvc.perform(get("/api/simulation/status").header("Authorization", bearer(adminToken)))
                .andExpect(jsonPath("$.state").value("COMPLETED"));

        // a vendor cannot buy
        mvc.perform(post("/api/customer/purchase").header("Authorization", bearer(vendor)))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidConfig_isRejected() throws Exception {
        String bad = """
                {"eventName":"","ticketPrice":100,"totalTickets":10,"maxTicketCapacity":50,
                 "releaseIntervalMs":100,"purchaseIntervalMs":100,"vendorCount":-1,"customerCount":1}
                """;
        mvc.perform(put("/api/config").header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------ helpers

    private void saveConfig(int total, int capacity, int vendors, int customers) throws Exception {
        String config = """
                {"eventName":"Test Gig","ticketPrice":1500,"totalTickets":%d,"maxTicketCapacity":%d,
                 "releaseIntervalMs":5,"purchaseIntervalMs":5,"vendorCount":%d,"customerCount":%d}
                """.formatted(total, capacity, vendors, customers);
        mvc.perform(put("/api/config").header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON).content(config))
                .andExpect(status().isOk());
    }

    private void waitForState(String expected) throws Exception {
        long deadline = System.currentTimeMillis() + 10_000;
        String state;
        do {
            Thread.sleep(100);
            String body = mvc.perform(get("/api/simulation/status").header("Authorization", bearer(adminToken)))
                    .andReturn().getResponse().getContentAsString();
            state = JsonPath.read(body, "$.state");
        } while (!expected.equals(state) && System.currentTimeMillis() < deadline);
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private String register(String role) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("user" + shortId(), role)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private static String registerJson(String username, String role) {
        return "{\"username\":\"%s\",\"password\":\"secret123\",\"fullName\":\"Test User\",\"role\":\"%s\"}"
                .formatted(username, role);
    }

    private static String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
