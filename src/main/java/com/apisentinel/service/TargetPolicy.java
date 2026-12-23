package com.apisentinel.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.util.Arrays;
import java.util.List;

@Service
public class TargetPolicy {
    public record Choice(String target, String label, boolean simulated) {}
    private final List<String> approved;
    private static final List<Choice> DEMOS = List.of(
        new Choice("demo:healthy", "Demo · Healthy service", true),
        new Choice("demo:slow", "Demo · Slow service", true),
        new Choice("demo:flaky", "Demo · Outage and recovery", true),
        new Choice("demo:retry", "Demo · Retry succeeds", true)
    );

    public TargetPolicy(@Value("${sentinel.approved-urls}") String urls) {
        approved = Arrays.stream(urls.split(",")).map(String::trim)
            .filter(s -> !s.isBlank()).filter(TargetPolicy::validHttps).distinct().toList();
    }

    private static boolean validHttps(String target) {
        try {
            URI uri = URI.create(target);
            return "https".equals(uri.getScheme()) && uri.getHost() != null &&
                uri.getRawUserInfo() == null && uri.getRawFragment() == null &&
                (uri.getPort() == -1 || uri.getPort() == 443);
        } catch (IllegalArgumentException ex) { return false; }
    }

    public boolean allowed(String target) {
        return DEMOS.stream().anyMatch(c -> c.target().equals(target)) || approved.contains(target);
    }

    public List<Choice> choices() {
        var all = new java.util.ArrayList<>(DEMOS);
        approved.forEach(url -> all.add(new Choice(url, url, false)));
        return List.copyOf(all);
    }
}
