package com.bank.ingestion.adapter.outbound.mongodb;

import com.bank.ingestion.adapter.outbound.mongodb.document.FileAuditDocument;
import com.bank.ingestion.adapter.outbound.mongodb.document.ProcessingLogEntry;
import com.bank.ingestion.domain.port.outbound.FileAuditRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Profile("demo")
public class MockFileAuditRepository implements FileAuditRepository {

    private static final Logger log = LoggerFactory.getLogger(MockFileAuditRepository.class);

    private final Map<String, FileAuditDocument> fileUploads = new ConcurrentHashMap<>();
    private final Map<String, List<ProcessingLogEntry>> processingLogs = new ConcurrentHashMap<>();

    @Override
    public void logProcessingStart(UUID fileId, String fileName) {
        String key = fileId.toString();
        String shortId = shorten(key, 8);
        FileAuditDocument fileUpload = fileUploads.computeIfAbsent(key, this::newFileAudit);
        fileUpload.setFileName(fileName);
        fileUpload.setStatus("PROCESSING");
        fileUpload.setStartedAt(Instant.now());

        appendLog(key, "INFO", "INGEST", "Processing started for file " + fileName);

        log.info("[MOCK-MONGO] upsert collection=file_uploads id={} status={} fileName={} startedAt={}",
            shortId, fileUpload.getStatus(), fileUpload.getFileName(), fileUpload.getStartedAt());
        log.debug("[MOCK-MONGO] full file_uploads id={}", fileUpload.getId());
    }

    @Override
    public void logProcessingComplete(UUID fileId, int successRows, int failedRows) {
        String key = fileId.toString();
        String shortId = shorten(key, 8);
        FileAuditDocument fileUpload = fileUploads.computeIfAbsent(key, this::newFileAudit);
        fileUpload.setStatus("COMPLETED");
        fileUpload.setSuccessRows(successRows);
        fileUpload.setFailedRows(failedRows);
        fileUpload.setCompletedAt(Instant.now());

        appendLog(key, "INFO", "INGEST", "Processing completed. successRows=" + successRows + ", failedRows=" + failedRows);

        log.info("[MOCK-MONGO] upsert collection=file_uploads id={} status={} successRows={} failedRows={} completedAt={}",
            shortId, fileUpload.getStatus(), fileUpload.getSuccessRows(), fileUpload.getFailedRows(), fileUpload.getCompletedAt());
        log.debug("[MOCK-MONGO] full file_uploads id={}", fileUpload.getId());
    }

    @Override
    public void logProcessingError(UUID fileId, String errorMessage) {
        String key = fileId.toString();
        String shortId = shorten(key, 8);
        FileAuditDocument fileUpload = fileUploads.computeIfAbsent(key, this::newFileAudit);
        fileUpload.setStatus("FAILED");
        fileUpload.setErrorMessage(errorMessage);
        fileUpload.setCompletedAt(Instant.now());

        appendLog(key, "ERROR", "INGEST", errorMessage);

        log.warn("[MOCK-MONGO] upsert collection=file_uploads id={} status={} errorMessage={} completedAt={}",
            shortId, fileUpload.getStatus(), fileUpload.getErrorMessage(), fileUpload.getCompletedAt());
        log.debug("[MOCK-MONGO] full file_uploads id={}", fileUpload.getId());
    }

    private FileAuditDocument newFileAudit(String id) {
        FileAuditDocument created = new FileAuditDocument();
        created.setId(id);
        return created;
    }

    private void appendLog(String fileId, String level, String phase, String message) {
        String shortId = shorten(fileId, 8);
        ProcessingLogEntry entry = new ProcessingLogEntry();
        entry.setTimestamp(Instant.now());
        entry.setLevel(level);
        entry.setPhase(phase);
        entry.setMessage(message);

        List<ProcessingLogEntry> entries = processingLogs.computeIfAbsent(fileId, k -> new ArrayList<>());
        entries.add(entry);

        log.info("[MOCK-MONGO] insert collection=processing_logs id={} level={} phase={} message={}",
                shortId, level, phase, message);
        log.debug("[MOCK-MONGO] full processing_logs id={}", fileId);
    }

    private static String shorten(String value, int visibleChars) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        if (value.length() <= visibleChars) {
            return value;
        }
        return value.substring(0, visibleChars) + "...";
    }
}
