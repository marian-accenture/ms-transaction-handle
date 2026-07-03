package com.bank.ingestion.application;

import com.bank.ingestion.application.service.FileValidationApplicationService;
import com.bank.ingestion.application.usecase.FileIngestionUseCaseImpl;
import com.bank.ingestion.domain.model.Account;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileProcessingOutcome;
import com.bank.ingestion.domain.model.FileStatus;
import com.bank.ingestion.domain.model.ParsedRow;
import com.bank.ingestion.domain.port.outbound.AccountRepository;
import com.bank.ingestion.domain.port.outbound.FileAuditRepository;
import com.bank.ingestion.domain.port.outbound.FileParserResolver;
import com.bank.ingestion.domain.port.outbound.IngestedFileRepository;
import com.bank.ingestion.domain.port.outbound.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileIngestionUseCaseImplTest {

    @Mock
    private FileParserResolver fileParserResolver;

    @Mock
    private FileValidationApplicationService validationService;

    @Mock
    private FileAuditRepository fileAuditRepository;

    @Mock
    private IngestedFileRepository ingestedFileRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private FileIngestionUseCaseImpl useCase;

    @Test
    void ingestReturnsCompletedWhenValidationAndPersistenceSucceed() throws Exception {
        UUID fileId = UUID.randomUUID();
    Path filePath = Path.of("ok.txt");
    ParsedRow row = new ParsedRow();
    row.setExternalRef("EXT-1");
    row.setTransactionAt("20240101120000");
    row.setType("DEBIT");
    row.setStatus("PENDING");
    row.setAmountCents("1000");
    row.setCurrency("ARS");
    row.setBenefactorCbu("1234567890123456789012");
    row.setBenefactorCuit("20123456789");
    row.setBenefactorName("Benefactor");
    row.setBeneficiaryCbu("2234567890123456789012");
    row.setBeneficiaryCuit("20987654321");
    row.setBeneficiaryName("Beneficiary");
    row.setDescription("desc");
    row.setFlagged("N");

    Account benefactor = new Account();
    benefactor.setId(UUID.randomUUID());
    Account beneficiary = new Account();
    beneficiary.setId(UUID.randomUUID());

    when(ingestedFileRepository.existsByChecksum("checksum-ok")).thenReturn(false);
    when(validationService.validateAndHandle(filePath, "checksum-ok", 300, Path.of("errores")))
        .thenReturn(new FileValidationApplicationService.ValidationResult(true, 1, List.of()));
    when(fileParserResolver.parse(filePath, fileId)).thenReturn(List.of(row));
    when(accountRepository.findByCbu(row.getBenefactorCbu())).thenReturn(Optional.of(benefactor));
    when(accountRepository.findByCbu(row.getBeneficiaryCbu())).thenReturn(Optional.of(beneficiary));
    when(transactionRepository.existsByExternalRef("EXT-1")).thenReturn(false);
    when(transactionRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
    when(ingestedFileRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        FileProcessingOutcome outcome = useCase.ingest(
                fileId,
                filePath,
            "ok.txt",
            FileFormat.TXT,
                "tester",
                "checksum-ok"
        );

        verify(fileParserResolver).ensureSupported(filePath);
    verify(fileAuditRepository).logProcessingStart(fileId, "ok.txt");
    verify(fileAuditRepository).logProcessingComplete(fileId, 1, 0);
        assertThat(outcome.getFileId()).isEqualTo(fileId);
        assertThat(outcome.getFileName()).isEqualTo("ok.txt");
        assertThat(outcome.getStatus()).isEqualTo(FileStatus.COMPLETED);
        assertThat(outcome.getTotalRows()).isEqualTo(1);
        assertThat(outcome.getSuccessRows()).isEqualTo(1);
        assertThat(outcome.getFailedRows()).isEqualTo(0);
        assertThat(outcome.getFlaggedCount()).isZero();
    }

    @Test
    void ingestReturnsFailedWhenFileValidationFails() {
        Path filePath = Path.of("delegation.txt");
    when(ingestedFileRepository.existsByChecksum("abc")).thenReturn(false);
    when(validationService.validateAndHandle(filePath, "abc", 300, Path.of("errores")))
        .thenReturn(new FileValidationApplicationService.ValidationResult(
            false,
            2,
            List.of(new FileValidationApplicationService.ValidationError(2, "INVALID_LINE_LENGTH", "bad length"))
        ));
    when(ingestedFileRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    FileProcessingOutcome outcome = useCase.ingest(
                UUID.randomUUID(),
                filePath,
                "delegation.txt",
                FileFormat.TXT,
                "tester",
                "abc"
        );

    ArgumentCaptor<String> errorMessageCaptor = ArgumentCaptor.forClass(String.class);
    verify(fileAuditRepository).logProcessingError(any(), errorMessageCaptor.capture());
    assertThat(outcome.getStatus()).isEqualTo(FileStatus.FAILED);
    assertThat(outcome.getTotalRows()).isEqualTo(2);
    assertThat(outcome.getFailedRows()).isEqualTo(1);
    assertThat(outcome.getErrorMessage()).isEqualTo("bad length");
    assertThat(errorMessageCaptor.getValue()).isEqualTo("bad length");
    }
}
