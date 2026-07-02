package com.bank.ingestion.application.usecase;

import com.bank.ingestion.application.service.FileValidationApplicationService;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileStatus;
import com.bank.ingestion.domain.model.IngestionSummary;
import com.bank.ingestion.domain.port.inbound.FileIngestionUseCase;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.UUID;

@Component
public class FileIngestionUseCaseImpl implements FileIngestionUseCase {

    private static final int FIXED_LINE_LENGTH = 300;
    private static final Path ERROR_DIRECTORY = Path.of("errores");

    private final FileValidationApplicationService validationService;

    public FileIngestionUseCaseImpl(FileValidationApplicationService validationService) {
        this.validationService = validationService;
    }

    @Override
    public IngestionSummary ingest(UUID fileId, Path filePath, String fileName,
                                   FileFormat fileFormat, String uploadedBy, String checksum) {
        FileValidationApplicationService.ValidationResult validationResult =
                validationService.validateAndHandle(filePath, checksum, FIXED_LINE_LENGTH, ERROR_DIRECTORY);

        IngestionSummary summary = new IngestionSummary();
        summary.setFileId(fileId);
        summary.setTotalRows(validationResult.detailRows());

        if (!validationResult.valid()) {
            summary.setStatus(FileStatus.FAILED);
            summary.setSuccessRows(0);
            summary.setFailedRows(Math.max(1, validationResult.errors().size()));
            return summary;
        }

        summary.setStatus(FileStatus.PROCESSING);
        summary.setSuccessRows(validationResult.detailRows());
        summary.setFailedRows(0);
        return summary;
    }
}
