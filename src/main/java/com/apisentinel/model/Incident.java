package com.apisentinel.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "incidents", indexes = @Index(name = "idx_incident_monitor", columnList = "monitor_id"))
public class Incident {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(name = "monitor_id", nullable = false)
    public Long monitorId;
    @Column(nullable = false, length = 80)
    public String monitorName;
    @Column(nullable = false)
    public boolean simulated;
    @Column(nullable = false)
    public Instant startedAt;
    public Instant resolvedAt;
    @Column(nullable = false, length = 250)
    public String reason;
    @Column(length = 80)
    public String resolution;
}
