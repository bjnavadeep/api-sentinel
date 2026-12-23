package com.apisentinel.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "check_results", indexes = @Index(name = "idx_check_monitor_time", columnList = "monitor_id,checked_at"))
public class CheckResult {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(name = "monitor_id", nullable = false)
    public Long monitorId;
    @Column(name = "checked_at", nullable = false)
    public Instant checkedAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12)
    public Status status;
    public Long latencyMs;
    public Integer httpCode;
    public int attempts;
    @Column(length = 250)
    public String message;
}
