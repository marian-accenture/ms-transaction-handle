package com.bank.ingestion.application.usecase;

import com.bank.ingestion.application.service.FileValidationApplicationService;
import com.bank.ingestion.domain.model.Account;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileStatus;
import com.bank.ingestion.domain.model.FileProcessingOutcome;
import com.bank.ingestion.domain.model.IngestedFile;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class FileIngestionUseCaseImpl implements FileIngestionUseCase {

    private static final Logger log = LoggerFactory.getLogger(FileIngestionUseCaseImpl.class);

    private static final int FIXED_LINE_LENGTH = 300;
    private static final int PERSIST_BATCH_SIZE = 5_000;
    private static final int LOOKUP_BATCH_SIZE = 5_000;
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
    public FileProcessingOutcome ingest(UUID fileId, Path filePath, String fileName,
                                        FileFormat fileFormat, String uploadedBy, String checksum) {
        Objects.requireNonNull(fileId, "fileId must not be null");
        Objects.requireNonNull(filePath, "filePath must not be null");
        Objects.requireNonNull(fileName, "fileName must not be null");
        Objects.requireNonNull(uploadedBy, "uploadedBy must not be null");

        FileProcessingOutcome outcome = new FileProcessingOutcome();
        outcome.setFileId(fileId);
        outcome.setFileName(fileName);

        long flowStartNanos = System.nanoTime();
        long validateMs = 0;
        long parseMs = 0;
        long persistMs = 0;
        long auditStartMs = 0;
        long auditCompleteMs = 0;
        String shortFileId = shorten(fileId.toString(), 8);

        log.info("[INGESTION] Start fileId={} fileName={} format={} uploadedBy={}",
            shortFileId, fileName, fileFormat, uploadedBy);
        log.debug("[INGESTION] Full fileId={}", fileId);

        if (checksum != null && !checksum.isBlank() && ingestedFileRepository.existsByChecksum(checksum)) {
            outcome.setStatus(FileStatus.DUPLICATE);
            outcome.setProcessedAt(Instant.now());
                log.warn("[INGESTION] Duplicate checksum detected. fileId={} checksum={}",
                    shortFileId,
                    shorten(checksum, 12));
                log.debug("[INGESTION] Full checksum={}", checksum);
            long auditErrorStartNanos = System.nanoTime();
            fileAuditRepository.logProcessingError(fileId, "Duplicate file checksum: " + checksum);
            long auditErrorMs = elapsedMillis(auditErrorStartNanos);
            log.info("[INGESTION] Stage timings (ms): auditError={} total={}",
                    auditErrorMs,
                    elapsedMillis(flowStartNanos));
            return outcome;
        }

        long auditStartNanos = System.nanoTime();
        fileAuditRepository.logProcessingStart(fileId, fileName);
        auditStartMs = elapsedMillis(auditStartNanos);

        try {
            fileParserResolver.ensureSupported(filePath);

            long validateStartNanos = System.nanoTime();
            FileValidationApplicationService.ValidationResult validationResult =
                    validationService.validateAndHandle(filePath, checksum, FIXED_LINE_LENGTH, ERROR_DIRECTORY);
            validateMs = elapsedMillis(validateStartNanos);

            log.info("[INGESTION] Validation result valid={} detailRows={} errors={} ({} ms)",
                    validationResult.valid(), validationResult.detailRows(), validationResult.errors().size(), validateMs);

            IngestedFile ingestedFile = buildIngestedFile(fileId, filePath, fileName, fileFormat, uploadedBy, checksum);
            ingestedFile.setTotalRows(validationResult.detailRows());

            if (!validationResult.valid()) {
                ingestedFile.setStatus(FileStatus.FAILED);
                ingestedFile.setSuccessRows(0);
                ingestedFile.setFailedRows(Math.max(1, validationResult.errors().size()));
                ingestedFile.setProcessedAt(Instant.now());
                ingestedFileRepository.save(ingestedFile);

                outcome.setStatus(FileStatus.FAILED);
                outcome.setTotalRows(validationResult.detailRows());
                outcome.setSuccessRows(0);
                outcome.setFailedRows(Math.max(1, validationResult.errors().size()));
                outcome.setErrorMessage(firstErrorMessage(validationResult));
                outcome.setProcessedAt(Instant.now());
                log.warn("[INGESTION] Validation failed fileId={} error={}", shortFileId, outcome.getErrorMessage());
                long auditErrorStartNanos = System.nanoTime();
                fileAuditRepository.logProcessingError(fileId, firstErrorMessage(validationResult));
                long auditErrorMs = elapsedMillis(auditErrorStartNanos);
                log.info("[INGESTION] Stage timings (ms): auditStart={} validate={} auditError={} total={}",
                    auditStartMs,
                    validateMs,
                    auditErrorMs,
                    elapsedMillis(flowStartNanos));
                return outcome;
            }

            ingestedFile.setStatus(FileStatus.PROCESSING);
            ingestedFileRepository.save(ingestedFile);

            long parseStartNanos = System.nanoTime();
            List<ParsedRow> parsedRows = fileParserResolver.parse(filePath, fileId);
            parseMs = elapsedMillis(parseStartNanos);
            log.info("[INGESTION] Parsed {} detail rows ({} ms)", parsedRows.size(), parseMs);

            Set<String> existingExternalRefs = findExistingExternalRefsInChunks(parsedRows);
            Map<String, Account> accountCacheByCbu = preloadAccountCache(parsedRows);
            Map<String, Account> pendingAccountsByCbu = new HashMap<>();
            Set<String> seenExternalRefs = new HashSet<>();
            List<Transaction> transactionBatch = new ArrayList<>(PERSIST_BATCH_SIZE);
            int failedRows = 0;
            int flaggedCount = 0;
            int successRows = 0;

            long persistStartNanos = System.nanoTime();
            for (ParsedRow parsedRow : parsedRows) {
                if ("Y".equalsIgnoreCase(parsedRow.getFlagged())) {
                    flaggedCount++;
                }

                String externalRef = parsedRow.getExternalRef();
                if (existingExternalRefs.contains(externalRef) || !seenExternalRefs.add(externalRef)) {
                    failedRows++;
                    continue;
                }

                Account benefactor = resolveOrStageAccount(
                        parsedRow.getBenefactorCbu(),
                        parsedRow.getBenefactorCuit(),
                        parsedRow.getBenefactorName(),
                        accountCacheByCbu,
                        pendingAccountsByCbu
                );
                Account beneficiary = resolveOrStageAccount(
                        parsedRow.getBeneficiaryCbu(),
                        parsedRow.getBeneficiaryCuit(),
                        parsedRow.getBeneficiaryName(),
                        accountCacheByCbu,
                        pendingAccountsByCbu
                );

                if (benefactor.getId() == null || beneficiary.getId() == null || pendingAccountsByCbu.size() >= PERSIST_BATCH_SIZE) {
                    flushPendingAccounts(pendingAccountsByCbu, accountCacheByCbu);
                    benefactor = accountCacheByCbu.get(parsedRow.getBenefactorCbu());
                    beneficiary = accountCacheByCbu.get(parsedRow.getBeneficiaryCbu());
                }

                transactionBatch.add(toTransaction(parsedRow, benefactor, beneficiary, fileId, uploadedBy));
                if (transactionBatch.size() >= PERSIST_BATCH_SIZE) {
                    flushPendingAccounts(pendingAccountsByCbu, accountCacheByCbu);
                    successRows += transactionRepository.saveAll(transactionBatch).size();
                    transactionBatch.clear();
                }
            }

            flushPendingAccounts(pendingAccountsByCbu, accountCacheByCbu);
            if (!transactionBatch.isEmpty()) {
                successRows += transactionRepository.saveAll(transactionBatch).size();
            }
            persistMs = elapsedMillis(persistStartNanos);
            int totalRows = parsedRows.size();

            log.info("[INGESTION] Persistence summary total={} success={} failed={} flagged={} ({} ms)",
                    totalRows, successRows, failedRows, flaggedCount, persistMs);

            ingestedFile.setStatus(failedRows == 0 ? FileStatus.COMPLETED : FileStatus.PROCESSING);
            ingestedFile.setSuccessRows(successRows);
            ingestedFile.setFailedRows(failedRows);
            ingestedFile.setProcessedAt(Instant.now());
            ingestedFileRepository.save(ingestedFile);

            outcome.setStatus(failedRows == 0 ? FileStatus.COMPLETED : FileStatus.PROCESSING);
            outcome.setTotalRows(totalRows);
            outcome.setSuccessRows(successRows);
            outcome.setFailedRows(failedRows);
            outcome.setFlaggedCount(flaggedCount);
            outcome.setProcessedAt(Instant.now());
            log.info("[INGESTION] End fileId={} status={}", shortFileId, outcome.getStatus());
                long auditCompleteStartNanos = System.nanoTime();
                fileAuditRepository.logProcessingComplete(fileId, successRows, failedRows);
                auditCompleteMs = elapsedMillis(auditCompleteStartNanos);
                log.info("[INGESTION] Stage timings (ms): auditStart={} validate={} parse={} persist={} auditComplete={} total={}",
                    auditStartMs,
                    validateMs,
                    parseMs,
                    persistMs,
                    auditCompleteMs,
                    elapsedMillis(flowStartNanos));
            return outcome;
        } catch (FileParsingException | RuntimeException ex) {
            IngestedFile ingestedFile = buildIngestedFile(fileId, filePath, fileName, fileFormat, uploadedBy, checksum);
            ingestedFile.setStatus(FileStatus.FAILED);
            ingestedFile.setProcessedAt(Instant.now());
            ingestedFileRepository.save(ingestedFile);

            outcome.setStatus(FileStatus.FAILED);
            outcome.setTotalRows(0);
            outcome.setSuccessRows(0);
            outcome.setFailedRows(1);
            outcome.setErrorMessage(ex.getMessage());
            outcome.setProcessedAt(Instant.now());
            long auditErrorStartNanos = System.nanoTime();
            log.error("[INGESTION] Processing error fileId={} message={}", shortFileId, ex.getMessage(), ex);
            fileAuditRepository.logProcessingError(fileId, ex.getMessage());
            long auditErrorMs = elapsedMillis(auditErrorStartNanos);
            log.info("[INGESTION] Stage timings (ms): auditStart={} validate={} parse={} persist={} auditError={} total={}",
                    auditStartMs,
                    validateMs,
                    parseMs,
                    persistMs,
                    auditErrorMs,
                    elapsedMillis(flowStartNanos));
            return outcome;
        }
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private String shorten(String value, int visibleChars) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        if (value.length() <= visibleChars) {
            return value;
        }
        return value.substring(0, visibleChars) + "...";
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

    private Set<String> findExistingExternalRefsInChunks(List<ParsedRow> parsedRows) {
        Set<String> externalRefs = new HashSet<>(parsedRows.size());
        for (ParsedRow parsedRow : parsedRows) {
            if (parsedRow.getExternalRef() != null && !parsedRow.getExternalRef().isBlank()) {
                externalRefs.add(parsedRow.getExternalRef());
            }
        }

        Set<String> existing = new HashSet<>();
        for (List<String> chunk : chunk(new ArrayList<>(externalRefs), LOOKUP_BATCH_SIZE)) {
            existing.addAll(transactionRepository.findExistingExternalRefs(chunk));
        }
        return existing;
    }

    private Map<String, Account> preloadAccountCache(List<ParsedRow> parsedRows) {
        Set<String> cbus = new HashSet<>(parsedRows.size() * 2);
        for (ParsedRow parsedRow : parsedRows) {
            if (parsedRow.getBenefactorCbu() != null && !parsedRow.getBenefactorCbu().isBlank()) {
                cbus.add(parsedRow.getBenefactorCbu());
            }
            if (parsedRow.getBeneficiaryCbu() != null && !parsedRow.getBeneficiaryCbu().isBlank()) {
                cbus.add(parsedRow.getBeneficiaryCbu());
            }
        }

        Map<String, Account> cache = new HashMap<>(cbus.size());
        for (List<String> chunk : chunk(new ArrayList<>(cbus), LOOKUP_BATCH_SIZE)) {
            for (Account account : accountRepository.findByCbuIn(chunk)) {
                cache.put(account.getCbu(), account);
            }
        }
        return cache;
    }

    private Account resolveOrStageAccount(String cbu, String cuit, String holderName,
                                          Map<String, Account> accountCacheByCbu,
                                          Map<String, Account> pendingAccountsByCbu) {
        Account cached = accountCacheByCbu.get(cbu);
        if (cached != null) {
            return cached;
        }

        Account pending = pendingAccountsByCbu.get(cbu);
        if (pending != null) {
            return pending;
        }

        Account account = new Account();
        account.setCbu(cbu);
        account.setCuit(cuit);
        account.setHolderName(holderName == null || holderName.isBlank() ? "UNKNOWN" : holderName);
        account.setActive(true);
        pendingAccountsByCbu.put(cbu, account);
        accountCacheByCbu.put(cbu, account);
        return account;
    }

    private void flushPendingAccounts(Map<String, Account> pendingAccountsByCbu,
                                      Map<String, Account> accountCacheByCbu) {
        if (pendingAccountsByCbu.isEmpty()) {
            return;
        }
        List<Account> savedAccounts = accountRepository.saveAll(new ArrayList<>(pendingAccountsByCbu.values()));
        for (Account savedAccount : savedAccounts) {
            accountCacheByCbu.put(savedAccount.getCbu(), savedAccount);
        }
        pendingAccountsByCbu.clear();
    }

    private <T> List<List<T>> chunk(List<T> source, int size) {
        List<List<T>> chunks = new ArrayList<>();
        for (int i = 0; i < source.size(); i += size) {
            chunks.add(source.subList(i, Math.min(i + size, source.size())));
        }
        return chunks;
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
