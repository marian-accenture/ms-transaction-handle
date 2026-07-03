package com.bank.ingestion.domain.port.inbound;

import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileProcessingOutcome;

import java.nio.file.Path;
import java.util.UUID;

public interface FileIngestionUseCase {

    FileProcessingOutcome ingest(UUID fileId, Path filePath, String fileName,
                                 FileFormat fileFormat, String uploadedBy, String checksum);
}
