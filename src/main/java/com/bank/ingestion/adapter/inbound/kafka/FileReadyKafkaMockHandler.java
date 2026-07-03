package com.bank.ingestion.adapter.inbound.kafka;

import com.bank.ingestion.adapter.inbound.kafka.dto.FileReadyEvent;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileProcessingOutcome;
import com.bank.ingestion.domain.port.inbound.FileIngestionUseCase;
import com.bank.ingestion.domain.port.outbound.FileProcessedEventPublisher;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Locale;

@Component
public class FileReadyKafkaMockHandler {

    private final FileIngestionUseCase fileIngestionUseCase;
    private final FileProcessedEventPublisher fileProcessedEventPublisher;

    public FileReadyKafkaMockHandler(FileIngestionUseCase fileIngestionUseCase,
                                     FileProcessedEventPublisher fileProcessedEventPublisher) {
        this.fileIngestionUseCase = fileIngestionUseCase;
        this.fileProcessedEventPublisher = fileProcessedEventPublisher;
    }

    public FileProcessingOutcome handle(FileReadyEvent event) {
        FileProcessingOutcome outcome = fileIngestionUseCase.ingest(
                event.eventId(),
                Path.of(event.filePath()),
                event.fileName(),
                FileFormat.valueOf(event.fileFormat().toUpperCase(Locale.ROOT)),
                event.uploadedBy(),
                event.checksum()
        );

        fileProcessedEventPublisher.publish(outcome);
        return outcome;
    }
}