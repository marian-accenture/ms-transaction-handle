package com.bank.ingestion.application;

import com.bank.ingestion.application.usecase.FileIngestionUseCaseImpl;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileStatus;
import com.bank.ingestion.domain.model.IngestionSummary;
import com.bank.ingestion.domain.port.outbound.FileParserResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FileIngestionUseCaseImplTest {

    @Mock
        private FileParserResolver fileParserResolver;

    @InjectMocks
    private FileIngestionUseCaseImpl useCase;

    @Test
    void ingestReturnsProcessingWhenParserSupportIsValidated() {
        UUID fileId = UUID.randomUUID();
        Path filePath = Path.of("ok.json");

        IngestionSummary summary = useCase.ingest(
                fileId,
                filePath,
                "ok.json",
                FileFormat.JSON,
                "tester",
                "checksum-ok"
        );

        verify(fileParserResolver).ensureSupported(filePath);
        assertThat(summary.getFileId()).isEqualTo(fileId);
        assertThat(summary.getStatus()).isEqualTo(FileStatus.PROCESSING);
        assertThat(summary.getTotalRows()).isEqualTo(0);
        assertThat(summary.getSuccessRows()).isEqualTo(0);
        assertThat(summary.getFailedRows()).isEqualTo(0);
    }

    @Test
    void ingestDelegatesParserSupportValidationWithExpectedPath() {
        Path filePath = Path.of("delegation.txt");

        useCase.ingest(
                UUID.randomUUID(),
                filePath,
                "delegation.txt",
                FileFormat.TXT,
                "tester",
                "abc"
        );

        ArgumentCaptor<Path> filePathCaptor = ArgumentCaptor.forClass(Path.class);
        verify(fileParserResolver).ensureSupported(filePathCaptor.capture());
        assertThat(filePathCaptor.getValue()).isEqualTo(filePath);
    }
}
