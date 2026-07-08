package com.bank.ingestion.application;

import com.bank.ingestion.application.dto.FileIngestionResult;
import com.bank.ingestion.application.dto.RowProcessingResult;
import com.bank.ingestion.application.service.FileValidationApplicationService;
import com.bank.ingestion.application.usecase.FileIngestionUseCaseImpl;
import com.bank.ingestion.domain.model.Account;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileStatus;
import com.bank.ingestion.domain.model.IngestedFile;
import com.bank.ingestion.domain.model.FileProcessingOutcome;
import com.bank.ingestion.domain.model.ParsedRow;
import com.bank.ingestion.domain.model.Transaction;
import com.bank.ingestion.domain.port.outbound.FileParsingException;
import com.bank.ingestion.domain.port.outbound.AccountRepository;
import com.bank.ingestion.domain.port.outbound.FileAuditRepository;
import com.bank.ingestion.domain.port.outbound.FileParserResolver;
import com.bank.ingestion.domain.port.outbound.IngestedFileRepository;
import com.bank.ingestion.domain.port.outbound.TransactionRepository;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationLayerTest {

    @Test
    void parsedRowGettersAndSetters() {
        com.bank.ingestion.application.dto.ParsedRow row = new com.bank.ingestion.application.dto.ParsedRow();
        row.setRecType("D");
        row.setExternalRef("EXT-001");
        row.setAmountCents("10000");
        row.setCurrency("ARS");
        row.setBenefactorCbu("1234567890123456789012");
        row.setBeneficiaryCbu("2234567890123456789012");

        assertThat(row.getRecType()).isEqualTo("D");
        assertThat(row.getExternalRef()).isEqualTo("EXT-001");
        assertThat(row.getAmountCents()).isEqualTo("10000");
        assertThat(row.getCurrency()).isEqualTo("ARS");
        assertThat(row.getBenefactorCbu()).isEqualTo("1234567890123456789012");
        assertThat(row.getBeneficiaryCbu()).isEqualTo("2234567890123456789012");
    }

    @Test
    void parsedRowRemainingFields() {
        com.bank.ingestion.application.dto.ParsedRow row = new com.bank.ingestion.application.dto.ParsedRow();
        row.setTransactionAt("20240101120000");
        row.setType("DEBIT");
        row.setStatus("PENDING");
        row.setBenefactorCuit("20123456789");
        row.setBenefactorName("Sender Name");
        row.setBeneficiaryCuit("20987654321");
        row.setBeneficiaryName("Receiver Name");
        row.setDescription("Payment for services");
        row.setFlagged("0");

        assertThat(row.getTransactionAt()).isEqualTo("20240101120000");
        assertThat(row.getType()).isEqualTo("DEBIT");
        assertThat(row.getStatus()).isEqualTo("PENDING");
        assertThat(row.getBenefactorCuit()).isEqualTo("20123456789");
        assertThat(row.getBenefactorName()).isEqualTo("Sender Name");
        assertThat(row.getBeneficiaryCuit()).isEqualTo("20987654321");
        assertThat(row.getBeneficiaryName()).isEqualTo("Receiver Name");
        assertThat(row.getDescription()).isEqualTo("Payment for services");
        assertThat(row.getFlagged()).isEqualTo("0");
    }

    @Test
    void fileIngestionResultGettersAndSetters() {
        FileIngestionResult result = new FileIngestionResult();
        UUID fileId = UUID.randomUUID();
        result.setFileId(fileId);
        result.setStatus(FileStatus.COMPLETED);
        result.setTotalRows(100);
        result.setSuccessRows(98);
        result.setFailedRows(2);

        assertThat(result.getFileId()).isEqualTo(fileId);
        assertThat(result.getStatus()).isEqualTo(FileStatus.COMPLETED);
        assertThat(result.getTotalRows()).isEqualTo(100);
        assertThat(result.getSuccessRows()).isEqualTo(98);
        assertThat(result.getFailedRows()).isEqualTo(2);
    }

    @Test
    void rowProcessingResultGettersAndSetters() {
        RowProcessingResult result = new RowProcessingResult();
        UUID txId = UUID.randomUUID();
        result.setTransactionId(txId);
        result.setSuccess(true);

        assertThat(result.getTransactionId()).isEqualTo(txId);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getWarnings()).isEmpty();
    }

    @Test
    void fileIngestionUseCaseImplCanBeInstantiated() {
        FileParserResolver fileParserResolver = new FileParserResolver() {
            @Override
            public void ensureSupported(Path filePath) {
                // no-op for constructor test
            }

            @Override
            public List<ParsedRow> parse(Path filePath, UUID fileId) throws FileParsingException {
                return List.of();
            }
        };
        assertThat(new FileIngestionUseCaseImpl(
                fileParserResolver,
                (filePath, checksum, expectedLineLength, errorDirectory) -> new FileValidationApplicationService.ValidationResult(true, 0, List.of()),
                new NoOpFileAuditRepository(),
                new InMemoryIngestedFileRepository(),
                new InMemoryTransactionRepository(),
                new InMemoryAccountRepository()
        )).isNotNull();
    }

    @Test
    void ingestIntegratesValidationAndReturnsCompletedSummary() {
        AtomicReference<Path> capturedPath = new AtomicReference<>();
        FileParserResolver fileParserResolver = new FileParserResolver() {
            @Override
            public void ensureSupported(Path filePath) {
                capturedPath.set(filePath);
            }

            @Override
            public List<ParsedRow> parse(Path filePath, UUID fileId) {
                return List.of();
            }
        };

        FileIngestionUseCaseImpl useCase = new FileIngestionUseCaseImpl(
                fileParserResolver,
                (filePath, checksum, expectedLineLength, errorDirectory) -> new FileValidationApplicationService.ValidationResult(true, 0, List.of()),
                new NoOpFileAuditRepository(),
                new InMemoryIngestedFileRepository(),
                new InMemoryTransactionRepository(),
                new InMemoryAccountRepository()
        );
        UUID fileId = UUID.randomUUID();
        Path filePath = Path.of("sample.json");

        FileProcessingOutcome outcome = useCase.ingest(fileId, filePath, "sample.json", FileFormat.JSON, "tester", "checksum");

        assertThat(capturedPath.get()).isEqualTo(filePath);
        assertThat(outcome.getFileId()).isEqualTo(fileId);
        assertThat(outcome.getFileName()).isEqualTo("sample.json");
        assertThat(outcome.getStatus()).isEqualTo(FileStatus.COMPLETED);
        assertThat(outcome.getTotalRows()).isZero();
        assertThat(outcome.getSuccessRows()).isZero();
        assertThat(outcome.getFailedRows()).isZero();
    }

    private static final class NoOpFileAuditRepository implements FileAuditRepository {

        @Override
        public void logProcessingStart(UUID fileId, String fileName) {}

        @Override
        public void logProcessingComplete(UUID fileId, int successRows, int failedRows) {}

        @Override
        public void logProcessingError(UUID fileId, String errorMessage) {}
    }

    private static final class InMemoryIngestedFileRepository implements IngestedFileRepository {

        @Override
        public IngestedFile save(IngestedFile ingestedFile) {
            return ingestedFile;
        }

        @Override
        public Optional<IngestedFile> findById(UUID id) {
            return Optional.empty();
        }

        @Override
        public boolean existsByChecksum(String checksum) {
            return false;
        }

        @Override
        public void updateStatus(UUID id, FileStatus status) {}
    }

    private static final class InMemoryTransactionRepository implements TransactionRepository {

        @Override
        public Transaction save(Transaction transaction) {
            return transaction;
        }

        @Override
        public List<Transaction> saveAll(List<Transaction> transactions) {
            return transactions;
        }

        @Override
        public boolean existsByExternalRef(String externalRef) {
            return false;
        }

        @Override
        public Set<String> findExistingExternalRefs(Collection<String> externalRefs) {
            return Set.of();
        }
    }

    private static final class InMemoryAccountRepository implements AccountRepository {

        @Override
        public Account save(Account account) {
            if (account.getId() == null) {
                account.setId(UUID.randomUUID());
            }
            return account;
        }

        @Override
        public Optional<Account> findByCbu(String cbu) {
            return Optional.empty();
        }

        @Override
        public List<Account> saveAll(List<Account> accounts) {
            return accounts.stream().map(this::save).toList();
        }

        @Override
        public List<Account> findByCbuIn(Collection<String> cbus) {
            return List.of();
        }

        @Override
        public boolean existsByCbu(String cbu) {
            return false;
        }
    }
}

