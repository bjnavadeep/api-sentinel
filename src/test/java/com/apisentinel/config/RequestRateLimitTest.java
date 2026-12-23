package com.apisentinel.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RequestRateLimitTest {
    @Test void limitsOneClientAndResetsNextWindow() {
        RequestRateLimit rate = new RequestRateLimit();
        assertTrue(rate.allow("login|one", 0, 2, 5));
        assertTrue(rate.allow("login|one", 1, 2, 5));
        assertFalse(rate.allow("login|one", 2, 2, 5));
        assertTrue(rate.allow("login|two", 3, 2, 5));
        assertTrue(rate.allow("login|one", 60_000, 2, 5));
    }
    @Test void limitsGlobalAttemptsEvenAcrossClients() {
        RequestRateLimit rate = new RequestRateLimit();
        assertTrue(rate.allow("signup|one", 0, 2, 3));
        assertTrue(rate.allow("signup|two", 0, 2, 3));
        assertTrue(rate.allow("signup|three", 0, 2, 3));
        assertFalse(rate.allow("signup|four", 0, 2, 3));
        assertTrue(rate.allow("login|five", 0, 2, 3));
    }
}
