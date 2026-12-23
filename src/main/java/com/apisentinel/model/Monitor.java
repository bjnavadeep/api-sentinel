package com.apisentinel.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "api_monitors", indexes = @Index(name="idx_monitor_owner", columnList="owner_id"))
public class Monitor {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    // Nullable only to permit upgrading existing version 1 databases.
    @Column(name="owner_id")
    public Long ownerId;
    @Column(nullable = false, length = 80)
    public String name;
    @Column(nullable = false, length = 500)
    public String target;
    @Column(nullable = false)
    public boolean simulated;
    @Column(nullable = false)
    public boolean active = true;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12)
    public Status status = Status.PENDING;
    public Long latencyMs;
    public Integer httpCode;
    public Instant lastChecked;
    public int attempts;
    public long totalChecks;
    public long successfulChecks;
    public long successfulLatencyTotal;
    @Column(nullable = false)
    public Instant createdAt = Instant.now();
    @Column(length = 250)
    public String message;

    public Monitor() {}
    public Monitor(String name, String target) {
        this.name = name;
        this.target = target;
        this.simulated = target.startsWith("demo:");
    }
}
