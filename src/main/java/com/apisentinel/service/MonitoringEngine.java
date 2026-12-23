package com.apisentinel.service;

import com.apisentinel.config.LiveUpdates;
import com.apisentinel.repository.MonitorRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.ArrayList;

@Service
public class MonitoringEngine {
    private static final Logger log = LoggerFactory.getLogger(MonitoringEngine.class);
    private final MonitorRepository monitors;
    private final RetryPolicy retry;
    private final CheckRecorder recorder;
    private final LiveUpdates updates;
    private final ExecutorService coordinator = Executors.newSingleThreadExecutor();
    private final ExecutorService workers = Executors.newFixedThreadPool(5);
    private final AtomicBoolean running = new AtomicBoolean(false);

    public MonitoringEngine(MonitorRepository monitors, RetryPolicy retry, CheckRecorder recorder, LiveUpdates updates) {
        this.monitors = monitors;
        this.retry = retry;
        this.recorder = recorder;
        this.updates = updates;
    }

    public boolean isRunning() { return running.get(); }

    @Scheduled(fixedDelayString = "${sentinel.interval-ms}", initialDelayString = "${sentinel.initial-delay-ms}")
    public void scheduledCheck() { trigger(); }

    public boolean trigger() { return trigger(null); }

    public boolean trigger(Long ownerId) {
        if (!running.compareAndSet(false, true)) return false;
        try {
            coordinator.submit(()->runCycle(ownerId));
            return true;
        } catch (RejectedExecutionException ex) {
            running.set(false);
            return false;
        }
    }

    private void runCycle(Long ownerId) {
        var notified = new java.util.HashSet<Long>();
        if(ownerId!=null) notified.add(ownerId);
        try {
            var tasks = new ArrayList<CompletableFuture<Void>>();
            var selected = ownerId==null ? monitors.findByOwnerIdIsNotNullAndActiveTrueOrderByIdAsc() : monitors.findByOwnerIdAndActiveTrueOrderByIdAsc(ownerId);
            for (var monitor : selected) {
                notified.add(monitor.ownerId);
                tasks.add(CompletableFuture.runAsync(() -> {
                    try {
                        recorder.record(monitor.id, retry.check(monitor));
                        updates.publish(monitor.ownerId);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    } catch (Exception ex) {
                        log.error("Monitoring failed for monitor {}", monitor.id, ex);
                    }
                }, workers));
            }
            CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).join();
        } catch (Exception ex) {
            log.error("Monitoring cycle failed", ex);
        } finally {
            running.set(false);
            notified.forEach(updates::publish);
        }
    }

    @PreDestroy public void shutdown() {
        coordinator.shutdownNow();
        workers.shutdownNow();
    }
}
