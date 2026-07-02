package com.bank.ingestion.adapter.outbound.postgres;

import com.bank.ingestion.adapter.outbound.postgres.entity.ValidationWarningEntity;
import com.bank.ingestion.domain.model.ValidationWarning;
import com.bank.ingestion.domain.port.outbound.ValidationWarningRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class ValidationWarningPostgresAdapter implements ValidationWarningRepository {

    private final ValidationWarningJpaRepository validationWarningJpaRepository;
    private final TransactionJpaRepository transactionJpaRepository;

    public ValidationWarningPostgresAdapter(ValidationWarningJpaRepository validationWarningJpaRepository,
                                            TransactionJpaRepository transactionJpaRepository) {
        this.validationWarningJpaRepository = validationWarningJpaRepository;
        this.transactionJpaRepository = transactionJpaRepository;
    }

    @Override
    public ValidationWarning save(ValidationWarning warning) {
        return toDomain(validationWarningJpaRepository.save(toEntity(warning)));
    }

    @Override
    public List<ValidationWarning> saveAll(List<ValidationWarning> warnings) {
        return validationWarningJpaRepository.saveAll(warnings.stream().map(this::toEntity).toList())
                .stream()
                .map(this::toDomain)
                .toList();
    }

    private ValidationWarningEntity toEntity(ValidationWarning warning) {
        ValidationWarningEntity entity = new ValidationWarningEntity();
        entity.setId(warning.getId());
        entity.setTransaction(transactionJpaRepository.findById(warning.getTransactionId())
                .orElseThrow(() -> new IllegalStateException("Transaction not found for warning")));
        entity.setWarningCode(warning.getWarningCode());
        entity.setWarningMessage(warning.getWarningMessage());
        entity.setCreatedAt(Instant.now());
        return entity;
    }

    private ValidationWarning toDomain(ValidationWarningEntity entity) {
        ValidationWarning warning = new ValidationWarning();
        warning.setId(entity.getId());
        warning.setTransactionId(entity.getTransaction().getId());
        warning.setWarningCode(entity.getWarningCode());
        warning.setWarningMessage(entity.getWarningMessage());
        return warning;
    }
}
