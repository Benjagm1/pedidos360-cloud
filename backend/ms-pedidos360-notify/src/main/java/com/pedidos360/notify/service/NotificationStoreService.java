package com.pedidos360.notify.service;

import com.pedidos360.notify.dto.DeadLetterRecord;
import com.pedidos360.notify.dto.ProcessedNotificationRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Almacén en memoria (sin base de datos) para:
 * - Control de idempotencia por eventId (evita reprocesar duplicados).
 * - Registro auditable en memoria de mensajes rechazados hacia DLQ.
 */
@Service
public class NotificationStoreService {

    private final int maxCacheSize;
    private final int maxDeadLetterSize;

    private final Map<String, ProcessedNotificationRecord> processedByEventId = new ConcurrentHashMap<>();
    private final Deque<String> insertionOrder = new ConcurrentLinkedDeque<>();
    private final Deque<DeadLetterRecord> deadLetters = new ConcurrentLinkedDeque<>();

    public NotificationStoreService(
            @Value("${pedidos360.notify.idempotency-cache-max-size:10000}") int maxCacheSize,
            @Value("${pedidos360.notify.dead-letter-log-max-size:500}") int maxDeadLetterSize
    ) {
        this.maxCacheSize = Math.max(100, maxCacheSize);
        this.maxDeadLetterSize = Math.max(50, maxDeadLetterSize);
    }

    /**
     * Registra atómicamente el eventId si no existe aún.
     * @return true si es nuevo (debe procesarse), false si es duplicado (ya procesado).
     */
    public boolean registerIfAbsent(ProcessedNotificationRecord record) {
        ProcessedNotificationRecord existing = processedByEventId.putIfAbsent(record.eventId(), record);
        if (existing != null) {
            return false;
        }
        insertionOrder.addLast(record.eventId());
        while (insertionOrder.size() > maxCacheSize) {
            String oldestKey = insertionOrder.pollFirst();
            if (oldestKey != null) {
                processedByEventId.remove(oldestKey);
            }
        }
        return true;
    }

    public boolean isAlreadyProcessed(String eventId) {
        return eventId != null && processedByEventId.containsKey(eventId);
    }

    public void recordDeadLetter(DeadLetterRecord deadLetter) {
        deadLetters.addFirst(deadLetter);
        while (deadLetters.size() > maxDeadLetterSize) {
            deadLetters.pollLast();
        }
    }

    public List<ProcessedNotificationRecord> getProcessedRecords() {
        List<ProcessedNotificationRecord> list = new ArrayList<>(processedByEventId.values());
        list.sort((a, b) -> b.processedAt().compareTo(a.processedAt()));
        return Collections.unmodifiableList(list);
    }

    public List<DeadLetterRecord> getDeadLetterRecords() {
        return List.copyOf(deadLetters);
    }
}
