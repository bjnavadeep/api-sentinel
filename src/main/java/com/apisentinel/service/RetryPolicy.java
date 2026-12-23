package com.apisentinel.service;

import com.apisentinel.model.Monitor;
import com.apisentinel.model.Status;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RetryPolicy {
    public record Outcome(Status status, Integer code, Long latencyMs, int attempts, String message) {}
    private final ProbeClient client;
    private final int maxAttempts;
    private final long slowMs;

    public RetryPolicy(ProbeClient client, @Value("${sentinel.max-attempts}") int maxAttempts,
                       @Value("${sentinel.slow-ms}") long slowMs) {
        this.client = client;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.slowMs = slowMs;
    }

    public Outcome check(Monitor monitor) throws InterruptedException {
        ProbeClient.Attempt result = null;
        for (int i = 1; i <= maxAttempts; i++) {
            result = client.probe(monitor, i);
            if (result.successful()) {
                Status status = result.latencyMs() >= slowMs ? Status.SLOW : Status.UP;
                return new Outcome(status, result.code(), result.latencyMs(), i, result.message());
            }
            // Retry transient network errors, HTTP 429 and 5xx; do not retry permanent 4xx or redirects.
            boolean retryable = result.code() == null || result.code() == 429 || result.code() >= 500;
            if (!retryable || i == maxAttempts)
                return new Outcome(Status.DOWN, result.code(), result.latencyMs(), i, result.message());
            Thread.sleep(150L * i);
        }
        throw new IllegalStateException("No probe attempt was performed");
    }
}
