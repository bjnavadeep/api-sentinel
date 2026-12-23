package com.apisentinel.service;

import com.apisentinel.model.*;
import com.apisentinel.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Service
public class CheckRecorder {
    private final MonitorRepository monitors;
    private final CheckRepository checks;
    private final IncidentRepository incidents;

    public CheckRecorder(MonitorRepository monitors, CheckRepository checks, IncidentRepository incidents) {
        this.monitors = monitors;
        this.checks = checks;
        this.incidents = incidents;
    }

    // A database row lock serializes the result transaction with pause/resume.
    @Transactional
    public void record(long id, RetryPolicy.Outcome result) {
        Monitor m = monitors.findForUpdate(id).orElseThrow();
        if (!m.active) return;
        Instant now = Instant.now();
        var check = new CheckResult();
        check.monitorId = id;
        check.checkedAt = now;
        check.status = result.status();
        check.httpCode = result.code();
        check.latencyMs = result.latencyMs();
        check.attempts = result.attempts();
        check.message = result.message();
        checks.save(check);

        m.status = check.status;
        m.httpCode = check.httpCode;
        m.latencyMs = check.latencyMs;
        m.attempts = check.attempts;
        m.lastChecked = now;
        m.message = check.message;
        m.totalChecks++;
        if (check.status == Status.UP || check.status == Status.SLOW) {
            m.successfulChecks++;
            m.successfulLatencyTotal += check.latencyMs;
        }

        var open = incidents.findFirstByMonitorIdAndResolvedAtIsNull(id);
        if (check.status == Status.DOWN && open.isEmpty()) {
            var incident = new Incident();
            incident.monitorId = id;
            incident.monitorName = m.name;
            incident.simulated = m.simulated;
            incident.startedAt = now;
            incident.reason = check.message;
            incidents.save(incident);
        } else if (check.status != Status.DOWN && open.isPresent()) {
            var incident = open.get();
            incident.resolvedAt = now;
            incident.resolution = "Service recovered";
            incidents.save(incident);
        }
        monitors.save(m);
    }
}
