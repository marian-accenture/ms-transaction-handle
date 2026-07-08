package com.bank.ingestion.adapter.inbound.rest.dto;

import com.bank.ingestion.domain.model.FileStatus;

import java.time.Instant;
import java.util.UUID;

public record DemoFileReadyResponse(
        UUID eventId,
        UUID fileId,
        String fileName,
        String filePath,
        String fileFormat,
        String checksum,
        FileStatus status,
        int totalRows,
        int successRows,
        int failedRows,
        int flaggedCount,
        Instant processedAt,
        String errorMessage
) {
}
