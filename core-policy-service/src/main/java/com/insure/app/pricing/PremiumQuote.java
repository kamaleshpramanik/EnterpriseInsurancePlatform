package com.insure.app.pricing;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

/** The parts of the pricing service's quote that the policy service keeps. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PremiumQuote(
        @JsonProperty("net_premium") BigDecimal netPremium,
        @JsonProperty("tax") BigDecimal tax,
        @JsonProperty("total_premium") BigDecimal totalPremium) { }
