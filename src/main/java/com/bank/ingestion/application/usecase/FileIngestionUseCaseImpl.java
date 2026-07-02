package com.bank.ingestion.application.usecase;

import com.bank.ingestion.application.service.FileValidationApplicationService;
import com.bank.ingestion.domain.model.Account;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileStatus;
import com.bank.ingestion.domain.model.IngestedFile;
import com.bank.ingestion.domain.model.IngestionSummary;
import com.bank.ingestion.domain.model.ParsedRow;
import com.bank.ingestion.domain.model.Transaction;
import com.bank.ingestion.domain.model.TransactionStatus;
import com.bank.ingestion.domain.model.TransactionType;
import com.bank.ingestion.domain.port.inbound.FileIngestionUseCase;
import com.bank.ingestion.domain.port.outbound.AccountRepository;
import com.bank.ingestion.domain.port.outbound.FileAuditRepository;
import com.bank.ingestion.domain.port.outbound.FileParsingException;
import com.bank.ingestion.domain.port.outbound.FileParserResolver;
import com.bank.ingestion.domain.port.outbound.IngestedFileRepository;
import com.bank.ingestion.domain.port.outbound.TransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Objects;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class FileIngestionUseCaseImpl implements FileIngestionUseCase {

    private static final int FIXED_LINE_LENGTH = 300;
    private static final Path ERROR_DIRECTORY = Path.of("errores");
    private static final DateTimeFormatter TRANSACTION_AT_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final FileParserResolver fileParserResolver;
    private final FileValidationApplicationService validationService;
    private final FileAuditRepository fileAuditRepository;
    private final IngestedFileRepository ingestedFileRepository;
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    @Autowired
    public FileIngestionUseCaseImpl(FileParserResolver fileParserResolver,
                                    FileValidationApplicationService validationService,
                                    FileAuditRepository fileAuditRepository,
                                    IngestedFileRepository ingestedFileRepository,
                                    TransactionRepository transactionRepository,
                                    AccountRepository accountRepository) {
        this.fileParserResolver = fileParserResolver;
        this.validationService = validationService;
        this.fileAuditRepository = fileAuditRepository;
        this.ingestedFileRepository = ingestedFileRepository;
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
    }

    @Override
    public IngestionSummary ingest(UUID fileId, Path filePath, String fileName,
                                   FileFormat fileFormat, String uploadedBy, String checksum) {
        Objects.requireNonNull(fileId, "fileId must not be null");
        Objects.requireNonNull(filePath, "filePath must not be null");
        Objects.requireNonNull(fileName, "fileName must not be null");
        Objects.requireNonNull(uploadedBy, "uploadedBy must not be null");

        IngestionSummary summary = new IngestionSummary();
        summary.setFileId(fileId);

        if (checksum != null && !checksum.isBlank() && ingestedFileRepository.existsByChecksum(checksum)) {
            summary.setStatus(FileStatus.DUPLICATE);
            fileAuditRepository.logProcessingError(fileId, "Duplicate file checksum: " + checksum);
            return summary;
        }

        fileAuditRepository.logProcessingStart(fileId, fileName);

        try {
            fileParserResolver.ensureSupported(filePath);

            FileValidationApplicationService.ValidationResult validationResult =
                    validationService.validateAndHandle(filePath, checksum, FIXED_LINE_LENGTH, ERROR_DIRECTORY);

            IngestedFile ingestedFile = buildIngestedFile(fileId, filePath, fileName, fileFormat, uploadedBy, checksum);
            ingestedFile.setTotalRows(validationResult.detailRows());

            if (!validationResult.valid()) {
                ingestedFile.setStatus(FileStatus.FAILED);
                ingestedFile.setSuccessRows(0);
                ingestedFile.setFailedRows(Math.max(1, validationResult.errors().size()));
                ingestedFile.setProcessedAt(Instant.now());
                ingestedFileRepository.save(ingestedFile);

                summary.setStatus(FileStatus.FAILED);
                summary.setTotalRows(validationResult.detailRows());
                summary.setSuccessRows(0);
                summary.setFailedRows(Math.max(1, validationResult.errors().size()));
                fileAuditRepository.logProcessingError(fileId, firstErrorMessage(validationResult));
                return summary;
            }

            ingestedFile.setStatus(FileStatus.PROCESSING);
            ingestedFileRepository.save(ingestedFile);

            List<ParsedRow> parsedRows = fileParserResolver.parse(filePath, fileId);
            List<Transaction> transactions = new ArrayList<>();
            int failedRows = 0;

            for (ParsedRow parsedRow : parsedRows) {
                if (transactionRepository.existsByExternalRef(parsedRow.getExternalRef())) {
                    failedRows++;
                    continue;
                }

                Account benefactor = resolveOrCreateAccount(
                        parsedRow.getBenefactorCbu(),
                        parsedRow.getBenefactorCuit(),
                        parsedRow.getBenefactorName()
                );
                Account beneficiary = resolveOrCreateAccount(
                        parsedRow.getBeneficiaryCbu(),
                        parsedRow.getBeneficiaryCuit(),
                        parsedRow.getBeneficiaryName()
                );
                transactions.add(toTransaction(parsedRow, benefactor, beneficiary, fileId, uploadedBy));
            }

            List<Transaction> savedTransactions = transactionRepository.saveAll(transactions);
            int successRows = savedTransactions.size();
            int totalRows = parsedRows.size();

            ingestedFile.setStatus(failedRows == 0 ? FileStatus.COMPLETED : FileStatus.PROCESSING);
            ingestedFile.setSuccessRows(successRows);
            ingestedFile.setFailedRows(failedRows);
            ingestedFile.setProcessedAt(Instant.now());
            ingestedFileRepository.save(ingestedFile);

            summary.setStatus(failedRows == 0 ? FileStatus.COMPLETED : FileStatus.PROCESSING);
            summary.setTotalRows(totalRows);
            summary.setSuccessRows(successRows);
            summary.setFailedRows(failedRows);
            fileAuditRepository.logProcessingComplete(fileId, successRows, failedRows);
            return summary;
        } catch (FileParsingException | RuntimeException ex) {
            IngestedFile ingestedFile = buildIngestedFile(fileId, filePath, fileName, fileFormat, uploadedBy, checksum);
            ingestedFile.setStatus(FileStatus.FAILED);
            ingestedFile.setProcessedAt(Instant.now());
            ingestedFileRepository.save(ingestedFile);
            fileAuditRepository.logProcessingError(fileId, ex.getMessage());

            summary.setStatus(FileStatus.FAILED);
            summary.setTotalRows(0);
            summary.setSuccessRows(0);
            summary.setFailedRows(1);
            return summary;
        }
    }

    private IngestedFile buildIngestedFile(UUID fileId, Path filePath, String fileName,
                                           FileFormat fileFormat, String uploadedBy, String checksum) {
        IngestedFile ingestedFile = new IngestedFile();
        ingestedFile.setId(fileId);
        ingestedFile.setFileName(fileName);
        ingestedFile.setFileFormat(fileFormat);
        ingestedFile.setChecksum(checksum == null ? "" : checksum);
        ingestedFile.setUploadedBy(uploadedBy);
        ingestedFile.setUploadedAt(Instant.now());
        try {
            ingestedFile.setFileSizeBytes(Files.size(filePath));
        } catch (IOException ignored) {
            ingestedFile.setFileSizeBytes(0L);
        }
        return ingestedFile;
    }

    private String firstErrorMessage(FileValidationApplicationService.ValidationResult validationResult) {
        return validationResult.errors().isEmpty()
                ? "File validation failed"
                : validationResult.errors().get(0).message();
    }

    private Account resolveOrCreateAccount(String cbu, String cuit, String holderName) {
        return accountRepository.findByCbu(cbu)
                .orElseGet(() -> {
                    Account account = new Account();
                    account.setCbu(cbu);
                    account.setCuit(cuit);
                    account.setHolderName(holderName == null || holderName.isBlank() ? "UNKNOWN" : holderName);
                    account.setActive(true);
                    return accountRepository.save(account);
                });
    }

    private Transaction toTransaction(ParsedRow parsedRow, Account benefactor, Account beneficiary,
                                      UUID fileId, String uploadedBy) {
        Transaction transaction = new Transaction();
        transaction.setExternalRef(parsedRow.getExternalRef());
        transaction.setTransactionAt(LocalDateTime.parse(parsedRow.getTransactionAt(), TRANSACTION_AT_FORMAT).toInstant(ZoneOffset.UTC));
        transaction.setType(TransactionType.valueOf(parsedRow.getType()));
        transaction.setStatus(TransactionStatus.valueOf(parsedRow.getStatus()));
        transaction.setAmountCents(Long.parseLong(parsedRow.getAmountCents()));
        transaction.setCurrency(parsedRow.getCurrency());
        transaction.setFlagged("Y".equalsIgnoreCase(parsedRow.getFlagged()));
        transaction.setBenefactorAccountId(benefactor.getId());
        transaction.setBeneficiaryAccountId(beneficiary.getId());
        transaction.setDescription(parsedRow.getDescription());
        transaction.setCreatedBy(uploadedBy);
        transaction.setFileId(fileId);
        return transaction;
    }
}
