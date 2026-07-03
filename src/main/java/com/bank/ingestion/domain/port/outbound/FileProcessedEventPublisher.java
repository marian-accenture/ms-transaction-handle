package com.bank.ingestion.domain.port.outbound;

import com.bank.ingestion.domain.model.FileProcessingOutcome;

public interface FileProcessedEventPublisher {

    void publish(FileProcessingOutcome outcome);
}