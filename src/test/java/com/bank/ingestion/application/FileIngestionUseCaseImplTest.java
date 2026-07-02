package com.bank.ingestion.application;

import com.bank.ingestion.application.service.FileValidationApplicationService;
import com.bank.ingestion.application.usecase.FileIngestionUseCaseImpl;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileStatus;
import com.bank.ingestion.domain.model.IngestionSummary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileIngestionUseCaseImplTest {

    @Mock
    private FileValidationApplicationService validationService;

    @InjectMocks
    private FileIngestionUseCaseImpl useCase;

    @Test
    void ingestReturnsProcessingWhenValidationIsSuccessful() {
        UUID fileId = UUID.randomUUID();
        Path filePath = Path.of("ok.txt");

        when(validationService.validateAndHandle(eq(filePath), eq("checksum-ok"), eq(300), eq(Path.of("errores"))))
                .thenReturn(new FileValidationApplicationService.ValidationResult(true, 3, List.of()));

        IngestionSummary summary = useCase.ingest(
                fileId,
                filePath,
                "ok.txt",
                FileFormat.TXT,
                "tester",
                "checksum-ok"
        );

        assertThat(summary.getFileId()).isEqualTo(fileId);
        assertThat(summary.getStatus()).isEqualTo(FileStatus.PROCESSING);
        assertThat(summary.getTotalRows()).isEqualTo(3);
        assertThat(summary.getSuccessRows()).isEqualTo(3);
        assertThat(summary.getFailedRows()).isEqualTo(0);
    }

    @Test
    void ingestReturnsFailedAndAtLeastOneFailedRowWhenValidationFailsWithoutErrorDetails() {
        Path filePath = Path.of("bad.txt");

        when(validationService.validateAndHandle(eq(filePath), eq("checksum-bad"), eq(300), eq(Path.of("errores"))))
                .thenReturn(new FileValidationApplicationService.ValidationResult(false, 10, List.of()));

        IngestionSummary summary = useCase.ingest(
                UUID.randomUUID(),
                filePath,
                "bad.txt",
                FileFormat.TXT,
                "tester",
                "checksum-bad"
        );

        assertThat(summary.getStatus()).isEqualTo(FileStatus.FAILED);
        assertThat(summary.getTotalRows()).isEqualTo(10);
        assertThat(summary.getSuccessRows()).isEqualTo(0);
        assertThat(summary.getFailedRows()).isEqualTo(1);
    }

    @Test
    void ingestDelegatesExpectedLineLengthAndErrorDirectory() {
        Path filePath = Path.of("delegation.txt");
        when(validationService.validateAndHandle(eq(filePath), eq("abc"), eq(300), eq(Path.of("errores"))))
                .thenReturn(new FileValidationApplicationService.ValidationResult(true, 1, List.of()));

        useCase.ingest(
                UUID.randomUUID(),
                filePath,
                "delegation.txt",
                FileFormat.TXT,
                "tester",
                "abc"
        );

        ArgumentCaptor<Path> errorDirectoryCaptor = ArgumentCaptor.forClass(Path.class);
        verify(validationService).validateAndHandle(eq(filePath), eq("abc"), eq(300), errorDirectoryCaptor.capture());
        assertThat(errorDirectoryCaptor.getValue()).isEqualTo(Path.of("errores"));
    }
}
