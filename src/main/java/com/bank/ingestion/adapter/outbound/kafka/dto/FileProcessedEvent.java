package com.bank.ingestion.adapter.outbound.kafka.dto;

import java.time.Instant;
import java.util.UUID;

public record FileProcessedEvent(
        UUID eventId,
        UUID fileId,
        String fileName,
        String status,
        Integer totalRows,
        Integer successRows,
        Integer failedRows,
        Integer flaggedCount,
        Instant processedAt,
        String errorMessage
) {
}