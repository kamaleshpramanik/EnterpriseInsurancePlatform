package com.insure.app.pricing;

import com.insure.app.service.exception.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/** Calls analytics-pricing-service to price a policy. */
@Component
public class PricingClient {

    private final RestClient http;

    public PricingClient(@Value("${pricing.base-url}") String baseUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(3).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(5).toMillis());
        // Buffer the body so a Content-Length header is sent: Django's dev server rejects chunked requests.
        this.http = RestClient.builder().baseUrl(baseUrl)
                .requestFactory(new BufferingClientHttpRequestFactory(factory)).build();
    }

    public PremiumQuote quote(String productCode, BigDecimal coverage, LocalDate dateOfBirth,
                              LocalDate effectiveDate, LocalDate expiryDate, int noClaimYears) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("product_code", productCode);
        body.put("coverage_amount", coverage);
        body.put("date_of_birth", dateOfBirth == null ? null : dateOfBirth.toString());
        body.put("effective_date", effectiveDate.toString());
        body.put("expiry_date", expiryDate.toString());
        body.put("no_claim_years", noClaimYears);
        try {
            return http.post().uri("/api/v1/premium/calculate/")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                        String reason = new String(res.getBody().readAllBytes()).strip();
                        if (reason.length() > 200) {
                            reason = reason.substring(0, 200);
                        }
                        throw new BusinessRuleException("Pricing refused the quote: " + reason);
                    })
                    .onStatus(HttpStatusCode::is5xxServerError, (req, res) -> {
                        throw new PricingUnavailableException("Pricing service error " + res.getStatusCode());
                    })
                    .body(PremiumQuote.class);
        } catch (ResourceAccessException e) {
            throw new PricingUnavailableException("Pricing service is not reachable");
        }
    }
}
