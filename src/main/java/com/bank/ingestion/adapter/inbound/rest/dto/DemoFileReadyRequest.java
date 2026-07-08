package com.bank.ingestion.adapter.inbound.rest.dto;

public record DemoFileReadyRequest(
        String fileName,
        String filePath,
        String checksum,
        String branchCode,
        String uploadedBy
) {
}
