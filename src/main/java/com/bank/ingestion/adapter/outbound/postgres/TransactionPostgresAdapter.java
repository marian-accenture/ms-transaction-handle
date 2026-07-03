package com.bank.ingestion.adapter.outbound.postgres;

import com.bank.ingestion.adapter.outbound.postgres.entity.TransactionEntity;
import com.bank.ingestion.domain.model.Transaction;
import com.bank.ingestion.domain.model.TransactionStatus;
import com.bank.ingestion.domain.model.TransactionType;
import com.bank.ingestion.domain.port.outbound.TransactionRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Component
public class TransactionPostgresAdapter implements TransactionRepository {

    private final TransactionJpaRepository transactionJpaRepository;
    private final AccountJpaRepository accountJpaRepository;
    private final IngestedFileJpaRepository ingestedFileJpaRepository;

    public TransactionPostgresAdapter(TransactionJpaRepository transactionJpaRepository,
                                      AccountJpaRepository accountJpaRepository,
                                      IngestedFileJpaRepository ingestedFileJpaRepository) {
        this.transactionJpaRepository = transactionJpaRepository;
        this.accountJpaRepository = accountJpaRepository;
        this.ingestedFileJpaRepository = ingestedFileJpaRepository;
    }

    @Override
    public Transaction save(Transaction transaction) {
        return toDomain(transactionJpaRepository.save(toEntity(transaction)));
    }

    @Override
    public List<Transaction> saveAll(List<Transaction> transactions) {
        return transactionJpaRepository.saveAll(transactions.stream().map(this::toEntity).toList())
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public boolean existsByExternalRef(String externalRef) {
        return transactionJpaRepository.existsByExternalRef(externalRef);
    }

    private TransactionEntity toEntity(Transaction transaction) {
        Instant now = Instant.now();
        TransactionEntity entity = new TransactionEntity();
        entity.setId(transaction.getId());
        entity.setExternalRef(transaction.getExternalRef());
        entity.setTransactionAt(transaction.getTransactionAt());
        entity.setIngestedAt(now);
        entity.setType(transaction.getType().name());
        entity.setStatus(transaction.getStatus().name());
        entity.setAmount(BigDecimal.valueOf(transaction.getAmountCents()));
        entity.setCurrency(transaction.getCurrency());
        entity.setBenefactor(accountJpaRepository.findById(transaction.getBenefactorAccountId())
                .orElseThrow(() -> new IllegalStateException("Benefactor account not found")));
        entity.setBeneficiary(accountJpaRepository.findById(transaction.getBeneficiaryAccountId())
                .orElseThrow(() -> new IllegalStateException("Beneficiary account not found")));
        entity.setDescription(transaction.getDescription());
        entity.setFile(ingestedFileJpaRepository.findById(transaction.getFileId())
                .orElseThrow(() -> new IllegalStateException("Ingested file not found")));
        entity.setCreatedBy(transaction.getCreatedBy());
        entity.setFlagged(transaction.isFlagged());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return entity;
    }

    private Transaction toDomain(TransactionEntity entity) {
        Transaction transaction = new Transaction();
        transaction.setId(entity.getId());
        transaction.setExternalRef(entity.getExternalRef());
        transaction.setTransactionAt(entity.getTransactionAt());
        transaction.setType(TransactionType.valueOf(entity.getType()));
        transaction.setStatus(TransactionStatus.valueOf(entity.getStatus()));
        transaction.setAmountCents(entity.getAmount().longValue());
        transaction.setCurrency(entity.getCurrency());
        transaction.setBenefactorAccountId(entity.getBenefactor().getId());
        transaction.setBeneficiaryAccountId(entity.getBeneficiary().getId());
        transaction.setDescription(entity.getDescription());
        transaction.setCreatedBy(entity.getCreatedBy());
        transaction.setFlagged(entity.isFlagged());
        transaction.setFileId(entity.getFile().getId());
        return transaction;
    }
}
