package com.bank.ingestion.adapter.outbound.kafka;

import com.bank.ingestion.adapter.outbound.kafka.dto.FileProcessedEvent;
import com.bank.ingestion.domain.model.FileProcessingOutcome;
import com.bank.ingestion.domain.port.outbound.FileProcessedEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("!kafka")
public class MockFileProcessedEventPublisher implements FileProcessedEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(MockFileProcessedEventPublisher.class);

    @Override
    public void publish(FileProcessingOutcome outcome) {
        FileProcessedEvent event = new FileProcessedEvent(
                UUID.randomUUID(),
                outcome.getFileId(),
                outcome.getFileName(),
                outcome.getStatus() == null ? "UNKNOWN" : outcome.getStatus().name(),
                outcome.getTotalRows() == 0 ? null : outcome.getTotalRows(),
                outcome.getSuccessRows() == 0 ? null : outcome.getSuccessRows(),
                outcome.getFailedRows() == 0 ? null : outcome.getFailedRows(),
                outcome.getFlaggedCount() == 0 ? null : outcome.getFlaggedCount(),
                outcome.getProcessedAt(),
                outcome.getErrorMessage()
        );
        log.info("Mock Kafka publish: {}", event);
    }
}