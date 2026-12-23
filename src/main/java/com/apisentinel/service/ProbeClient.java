package com.apisentinel.service;

import com.apisentinel.model.Monitor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

@Service
public class ProbeClient {
    public record Attempt(Integer code, Long latencyMs, String message) {
        public boolean successful() { return code != null && code >= 200 && code < 300; }
    }
    private final HttpClient http;
    private final TargetPolicy policy;
    private final Duration timeout;

    public ProbeClient(TargetPolicy policy, @Value("${sentinel.timeout-ms}") long timeoutMs) {
        this.policy = policy;
        this.timeout = Duration.ofMillis(timeoutMs);
        this.http = HttpClient.newBuilder().connectTimeout(timeout)
            .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    public Attempt probe(Monitor monitor, int attempt) throws InterruptedException {
        if (!policy.allowed(monitor.target)) return new Attempt(null, null, "Target is no longer approved");
        if (monitor.simulated) return simulate(monitor, attempt);
        long start = System.nanoTime();
        try {
            var request = HttpRequest.newBuilder(URI.create(monitor.target))
                .timeout(timeout).header("User-Agent", "API-Sentinel/1.0")
                .GET().build();
            // Do not retain response bodies: this monitor measures time to response headers.
            var response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            long latency = (System.nanoTime() - start) / 1_000_000;
            try (var body = response.body()) { /* close without downloading */ }
            return new Attempt(response.statusCode(), latency, "HTTP " + response.statusCode());
        } catch (HttpTimeoutException e) {
            return new Attempt(null, null, "Request timed out");
        } catch (IOException e) {
            return new Attempt(null, null, "Connection failed");
        } catch (IllegalArgumentException e) {
            return new Attempt(null, null, "Invalid endpoint");
        }
    }

    private Attempt simulate(Monitor m, int attempt) {
        long cycle = m.totalChecks % 4;
        return switch (m.target) {
            case "demo:slow" -> new Attempt(200, 1450L + 130 * cycle, "Simulated slow response");
            case "demo:flaky" -> (cycle == 1 || cycle == 2)
                ? new Attempt(503, 82L, "Simulated HTTP 503 outage")
                : new Attempt(200, 170L + 35 * cycle, "Simulated healthy response");
            case "demo:retry" -> attempt == 1
                ? new Attempt(null, null, "Simulated transient timeout")
                : new Attempt(200, 220L + 20 * cycle, "Simulated recovery after retry");
            default -> new Attempt(200, 95L + 37 * cycle, "Simulated healthy response");
        };
    }
}
