package com.example.booking.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Broadcasts real-time booking/pricing/catalog updates to connected browsers via SSE
 * and exposes an in-memory monotonic version for lightweight fallback polling.
 */
@Component
@Slf4j
public class BookingEventBroker {

    private final AtomicLong version = new AtomicLong(1);
    private volatile String lastEventType = "INIT";
    private volatile String lastMessage = "";
    private volatile String updatedAt = Instant.now().toString();
    private final CopyOnWriteArrayList<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public void publish(String eventType, String message) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    doPublish(eventType, message);
                }
            });
        } else {
            doPublish(eventType, message);
        }
    }

    private void doPublish(String eventType, String message) {
        long nextVer = version.incrementAndGet();
        lastEventType = eventType != null ? eventType : "UPDATED";
        lastMessage = message != null ? message : "";
        updatedAt = Instant.now().toString();

        Map<String, Object> payload = snapshotPayload(nextVer, lastEventType, lastMessage, updatedAt);
        List<SseEmitter> dead = new java.util.ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("sync").data(payload));
            } catch (Exception e) {
                dead.add(emitter);
            }
        }
        if (!dead.isEmpty()) {
            emitters.removeAll(dead);
        }
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(5 * 60 * 1000L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> {
            emitters.remove(emitter);
            emitter.complete();
        });
        emitter.onError(ex -> emitters.remove(emitter));

        try {
            emitter.send(SseEmitter.event().name("sync").data(snapshot()));
        } catch (Exception e) {
            emitters.remove(emitter);
        }
        return emitter;
    }

    public Map<String, Object> snapshot() {
        return snapshotPayload(version.get(), lastEventType, lastMessage, updatedAt);
    }

    private static Map<String, Object> snapshotPayload(long ver, String type, String message, String ts) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("version", ver);
        map.put("type", type);
        map.put("message", message);
        map.put("updatedAt", ts);
        return map;
    }

    @Scheduled(fixedRate = 25000)
    public void heartbeat() {
        if (emitters.isEmpty()) {
            return;
        }
        List<SseEmitter> dead = new java.util.ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (Exception e) {
                dead.add(emitter);
            }
        }
        if (!dead.isEmpty()) {
            emitters.removeAll(dead);
        }
    }
}
