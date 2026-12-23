package com.apisentinel.web;

import com.apisentinel.config.LiveUpdates;
import com.apisentinel.config.WorkspaceUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.apisentinel.model.*;
import com.apisentinel.repository.*;
import com.apisentinel.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api")
public class MonitoringController {
    private final MonitorRepository monitors;
    private final CheckRepository checks;
    private final IncidentRepository incidents;
    private final MonitorService service;
    private final MonitoringEngine engine;
    private final TargetPolicy policy;
    private final LiveUpdates updates;
    private final long intervalMs;
    private final long slowMs;

    public MonitoringController(MonitorRepository monitors, CheckRepository checks,
            IncidentRepository incidents, MonitorService service, MonitoringEngine engine,
            TargetPolicy policy, LiveUpdates updates,
            @Value("${sentinel.interval-ms}") long intervalMs,
            @Value("${sentinel.slow-ms}") long slowMs) {
        this.monitors = monitors;
        this.checks = checks;
        this.incidents = incidents;
        this.service = service;
        this.engine = engine;
        this.policy = policy;
        this.updates = updates;
        this.intervalMs = intervalMs;
        this.slowMs = slowMs;
    }

    public record AddRequest(@NotBlank @Size(max=80) String name,
                             @NotBlank @Size(max=500) String target) {}
    public record ActiveRequest(@NotNull Boolean active) {}
    public record MonitorView(Long id, String name, String target, boolean simulated,
        boolean active, Status status, Long latencyMs, Integer httpCode, Instant lastChecked,
        int attempts, long totalChecks, Double uptime, String message) {
        static MonitorView from(Monitor m) {
            return new MonitorView(m.id, m.name, m.target, m.simulated, m.active, m.status,
                m.latencyMs, m.httpCode, m.lastChecked, m.attempts, m.totalChecks,
                percentage(m.successfulChecks, m.totalChecks), m.message);
        }
    }
    public record Dashboard(List<MonitorView> monitors, long total, long up, long slow, long down,
        long pending, long paused, Double uptime, Long avgLatency, long openIncidents,
        long totalChecks, boolean running, long intervalMs, long slowMs,
        List<CheckResult> recentChecks, List<Incident> incidents) {}

    private static Double percentage(long good, long total) {
        return total == 0 ? null : 100.0 * good / total;
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard(@AuthenticationPrincipal WorkspaceUser user) {
        var all = monitors.findByOwnerIdOrderByIdAsc(user.id());
        var ids = all.stream().map(m->m.id).toList();
        long totalChecks = all.stream().mapToLong(m -> m.totalChecks).sum();
        long good = all.stream().mapToLong(m -> m.successfulChecks).sum();
        long latency = all.stream().mapToLong(m -> m.successfulLatencyTotal).sum();
        return new Dashboard(all.stream().map(MonitorView::from).toList(), all.size(),
            count(all, Status.UP), count(all, Status.SLOW), count(all, Status.DOWN),
            count(all, Status.PENDING), all.stream().filter(m -> !m.active).count(),
            percentage(good, totalChecks), good == 0 ? null : Math.round((double)latency / good),
            ids.isEmpty()?0:incidents.countByMonitorIdInAndResolvedAtIsNull(ids), totalChecks, engine.isRunning(), intervalMs, slowMs,
            ids.isEmpty()?List.of():checks.findTop15ByMonitorIdInOrderByIdDesc(ids), ids.isEmpty()?List.of():incidents.findTop100ByMonitorIdInOrderByIdDesc(ids));
    }
    private long count(List<Monitor> all, Status status) {
        return all.stream().filter(m -> m.active && m.status == status).count();
    }

    @GetMapping("/targets")
    public List<TargetPolicy.Choice> targets() { return policy.choices(); }

    @PostMapping("/monitors")
    @ResponseStatus(HttpStatus.CREATED)
    public MonitorView add(@AuthenticationPrincipal WorkspaceUser user, @Valid @RequestBody AddRequest request) {
        Monitor saved = service.add(user.id(), request.name(), request.target());
        updates.publish(user.id());
        return MonitorView.from(saved);
    }

    @PatchMapping("/monitors/{id}/active")
    public MonitorView active(@AuthenticationPrincipal WorkspaceUser user, @PathVariable long id, @Valid @RequestBody ActiveRequest request) {
        Monitor saved = service.setActive(user.id(), id, request.active());
        updates.publish(user.id());
        return MonitorView.from(saved);
    }

    @GetMapping("/monitors/{id}/history")
    public List<CheckResult> history(@AuthenticationPrincipal WorkspaceUser user, @PathVariable long id) {
        if (!monitors.existsByIdAndOwnerId(id,user.id()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Monitor not found");
        return checks.findTop40ByMonitorIdOrderByIdDesc(id);
    }

    @PostMapping("/checks/run")
    public ResponseEntity<Map<String, String>> checkNow(@AuthenticationPrincipal WorkspaceUser user) {
        boolean started = engine.trigger(user.id());
        return ResponseEntity.status(started ? HttpStatus.ACCEPTED : HttpStatus.CONFLICT)
            .body(Map.of("message", started ? "Monitoring cycle started" : "A monitoring cycle is already running"));
    }
}
