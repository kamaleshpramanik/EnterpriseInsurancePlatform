package com.insure.app.pricing;

public class PricingUnavailableException extends RuntimeException {
    public PricingUnavailableException(String message) {
        super(message);
    }
}
