package com.apisentinel.service;

import com.apisentinel.model.*;
import com.apisentinel.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;

@Service
public class MonitorService {
    private final MonitorRepository monitors;
    private final IncidentRepository incidents;
    private final TargetPolicy policy;
    private final AccountRepository accounts;

    public MonitorService(MonitorRepository monitors, IncidentRepository incidents, TargetPolicy policy, AccountRepository accounts) {
        this.monitors = monitors;
        this.incidents = incidents;
        this.policy = policy;
        this.accounts = accounts;
    }

    @Transactional
    public Monitor add(Long ownerId, String name, String target) {
        if (!policy.allowed(target))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an approved HTTPS endpoint or a demo target");
        accounts.lockAccount(ownerId).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Account not found"));
        if (monitors.countByOwnerId(ownerId) >= 25)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This training instance supports up to 25 monitors");
        Monitor m = new Monitor(name.trim(), target);
        m.ownerId = ownerId;
        return monitors.save(m);
    }

    @Transactional
    public Monitor setActive(Long ownerId, long id, boolean active) {
        var monitor = monitors.findOwnedForUpdate(id, ownerId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Monitor not found"));
        if (monitor.active == active) return monitor;
        monitor.active = active;
        // A resumed monitor has no current observation until the next check.
        if (active) monitor.status = Status.PENDING;
        if (!active) incidents.findFirstByMonitorIdAndResolvedAtIsNull(id).ifPresent(incident -> {
            incident.resolvedAt = Instant.now();
            incident.resolution = "Monitoring paused (recovery not verified)";
            incidents.save(incident);
        });
        return monitors.save(monitor);
    }
}
