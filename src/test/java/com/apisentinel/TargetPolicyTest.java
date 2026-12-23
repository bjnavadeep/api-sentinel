package com.apisentinel;

import com.apisentinel.service.TargetPolicy;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TargetPolicyTest {
    @Test void onlyExactApprovedEndpointsAndDemoTargetsAreAccepted() {
        var policy = new TargetPolicy("https://example.com/,http://example.com/");
        assertTrue(policy.allowed("https://example.com/"));
        assertTrue(policy.allowed("demo:flaky"));
        assertFalse(policy.allowed("http://example.com/"));
        assertFalse(policy.allowed("https://example.com/other"));
        assertFalse(policy.allowed("http://localhost:8080/"));
        assertFalse(policy.allowed("https://example.com@localhost/"));
        assertFalse(policy.allowed("https://169.254.169.254/"));
    }
}
