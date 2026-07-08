package com.bank.ingestion.adapter.inbound.kafka;

import com.bank.ingestion.adapter.inbound.kafka.dto.FileReadyEvent;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileProcessingOutcome;
import com.bank.ingestion.domain.port.inbound.FileIngestionUseCase;
import com.bank.ingestion.domain.port.outbound.FileProcessedEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Locale;

@Component
public class FileReadyKafkaMockHandler {

    private static final Logger log = LoggerFactory.getLogger(FileReadyKafkaMockHandler.class);

    private final FileIngestionUseCase fileIngestionUseCase;
    private final FileProcessedEventPublisher fileProcessedEventPublisher;

    public FileReadyKafkaMockHandler(FileIngestionUseCase fileIngestionUseCase,
                                     FileProcessedEventPublisher fileProcessedEventPublisher) {
        this.fileIngestionUseCase = fileIngestionUseCase;
        this.fileProcessedEventPublisher = fileProcessedEventPublisher;
    }

    public FileProcessingOutcome handle(FileReadyEvent event) {
        String shortEventId = shorten(event.eventId() == null ? null : event.eventId().toString(), 8);
        log.info("[MOCK-INBOUND] Received FileReadyEvent id={} file={} format={} uploadedBy={}",
                shortEventId, event.fileName(), event.fileFormat(), event.uploadedBy());
        log.debug("[MOCK-INBOUND] Full eventId={}", event.eventId());

        FileProcessingOutcome outcome = fileIngestionUseCase.ingest(
                event.eventId(),
                Path.of(event.filePath()),
                event.fileName(),
                FileFormat.valueOf(event.fileFormat().toUpperCase(Locale.ROOT)),
                event.uploadedBy(),
                event.checksum()
        );

        fileProcessedEventPublisher.publish(outcome);
        String shortFileId = shorten(outcome.getFileId() == null ? null : outcome.getFileId().toString(), 8);
        log.info("[MOCK-INBOUND] File processing finished with status={} for fileId={}",
                outcome.getStatus(), shortFileId);
        log.debug("[MOCK-INBOUND] Full fileId={}", outcome.getFileId());
        return outcome;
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