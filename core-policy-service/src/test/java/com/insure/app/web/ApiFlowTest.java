package com.insure.app.web;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

import com.insure.app.pricing.PremiumQuote;
import com.insure.app.pricing.PricingClient;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * End-to-end API test against a real PostgreSQL (localhost:5432, or DB_HOST).
 * Start one with: docker compose up -d postgres
 */
@SpringBootTest(properties = "app.seed-demo-data=false")
@AutoConfigureMockMvc
@Transactional
class ApiFlowTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean PricingClient pricing;

    @BeforeEach
    void pricingQuotes() {
        when(pricing.quote(any(), any(), any(), any(), any(), anyInt()))
                .thenReturn(new PremiumQuote(new BigDecimal("15000"), new BigDecimal("2700"), new BigDecimal("17700")));
    }

    private String login(String user) throws Exception {
        String body = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user + "\",\"password\":\"demo123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asText();
    }

    private JsonNode call(String token, String method, String url, String body, int expected) throws Exception {
        var req = switch (method) {
            case "GET" -> get(url);
            default -> post(url);
        };
        req.header("Authorization", token).contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            req.content(body);
        }
        String out = mvc.perform(req).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
        return out.isEmpty() ? null : json.readTree(out);
    }

    @Test
    void healthIsPublicAndApiNeedsLogin() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/policies")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"agent\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongRoleIsForbidden() throws Exception {
        String adjuster = login("adjuster");
        call(adjuster, "POST", "/customers", """
                {"email":"x@example.com","firstName":"X","lastName":"Y","dateOfBirth":"1990-01-01"}
                """, 403);
    }

    @Test
    void fullCustomerPolicyClaimFlow() throws Exception {
        String agent = login("agent");
        String underwriter = login("underwriter");
        String adjusterToken = login("adjuster");
        LocalDate today = LocalDate.now();

        // Onboard a customer; a policy cannot be issued until KYC is verified
        long customerId = call(agent, "POST", "/customers", """
                {"email":"flow.test@example.com","firstName":"Flow","lastName":"Test","dateOfBirth":"1990-05-20"}
                """, 201).get("id").asLong();
        String policyBody = """
                {"customerId":%d,"productCode":"AUTO","effectiveDate":"%s","expiryDate":"%s","coverageAmount":500000}
                """.formatted(customerId, today.minusDays(30), today.plusDays(335));
        call(agent, "POST", "/policies", policyBody, 409);
        call(underwriter, "POST", "/customers/" + customerId + "/kyc", "{\"status\":\"VERIFIED\"}", 200);

        // Issue and activate the policy
        JsonNode policy = call(agent, "POST", "/policies", policyBody, 201);
        long policyId = policy.get("id").asLong();
        mvc.perform(get("/policies/" + policyId).header("Authorization", agent))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.premium").value(17700.0))
                .andExpect(jsonPath("$.policyNumber", startsWith("POL-")));
        call(underwriter, "POST", "/policies/" + policyId + "/activate", null, 200);

        // File, assign, approve and close a claim
        long claimId = call(agent, "POST", "/claims", """
                {"policyId":%d,"incidentDate":"%s","lossAmount":25000,"description":"Side mirror broken"}
                """.formatted(policyId, today.minusDays(2)), 201).get("id").asLong();
        long adjusterId = call(adjusterToken, "GET", "/auth/me", null, 200).get("id").asLong();
        call(underwriter, "POST", "/claims/" + claimId + "/assign", "{\"adjusterId\":" + adjusterId + "}", 200);
        call(adjusterToken, "POST", "/claims/" + claimId + "/approve", "{\"notes\":\"Verified\"}", 200);
        call(adjusterToken, "POST", "/claims/" + claimId + "/close", null, 200);

        // The audit trail has every step in order
        mvc.perform(get("/claims/" + claimId + "/events").header("Authorization", agent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].eventType", contains("FILED", "ASSIGNED", "APPROVED", "CLOSED")));

        // Closing again breaks a business rule
        call(adjusterToken, "POST", "/claims/" + claimId + "/close", null, 409);
    }
}
