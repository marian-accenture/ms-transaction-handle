package com.bank.ingestion.adapter.outbound.postgres.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PostgresEntityTest {

    @Test
    void accountEntityGettersAndSetters() {
        AccountEntity entity = new AccountEntity();
        UUID id = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-07-01T10:15:30Z");
        Instant updatedAt = Instant.parse("2026-07-01T11:15:30Z");

        entity.setId(id);
        entity.setCbu("1234567890123456789012");
        entity.setCuit("20123456789");
        entity.setHolderName("Holder Name");
        entity.setActive(false);
        entity.setCreatedAt(createdAt);
        entity.setUpdatedAt(updatedAt);

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getCbu()).isEqualTo("1234567890123456789012");
        assertThat(entity.getCuit()).isEqualTo("20123456789");
        assertThat(entity.getHolderName()).isEqualTo("Holder Name");
        assertThat(entity.isActive()).isFalse();
        assertThat(entity.getCreatedAt()).isEqualTo(createdAt);
        assertThat(entity.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void ingestedFileEntityGettersAndSetters() {
        IngestedFileEntity entity = new IngestedFileEntity();
        UUID id = UUID.randomUUID();
        Instant uploadedAt = Instant.parse("2026-07-01T10:15:30Z");
        Instant processedAt = Instant.parse("2026-07-01T11:15:30Z");

        entity.setId(id);
        entity.setFileName("batch.txt");
        entity.setFileFormat("TXT");
        entity.setStatus("FAILED");
        entity.setChecksum("abc123");
        entity.setFileSizeBytes(1024L);
        entity.setTotalRows(25);
        entity.setSuccessRows(20);
        entity.setFailedRows(5);
        entity.setUploadedBy("tester");
        entity.setUploadedAt(uploadedAt);
        entity.setProcessedAt(processedAt);

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getFileName()).isEqualTo("batch.txt");
        assertThat(entity.getFileFormat()).isEqualTo("TXT");
        assertThat(entity.getStatus()).isEqualTo("FAILED");
        assertThat(entity.getChecksum()).isEqualTo("abc123");
        assertThat(entity.getFileSizeBytes()).isEqualTo(1024L);
        assertThat(entity.getTotalRows()).isEqualTo(25);
        assertThat(entity.getSuccessRows()).isEqualTo(20);
        assertThat(entity.getFailedRows()).isEqualTo(5);
        assertThat(entity.getUploadedBy()).isEqualTo("tester");
        assertThat(entity.getUploadedAt()).isEqualTo(uploadedAt);
        assertThat(entity.getProcessedAt()).isEqualTo(processedAt);
    }

    @Test
    void transactionEntityGettersAndSetters() {
        TransactionEntity entity = new TransactionEntity();
        UUID id = UUID.randomUUID();
        Instant transactionAt = Instant.parse("2026-07-01T10:15:30Z");
        Instant ingestedAt = Instant.parse("2026-07-01T10:16:30Z");
        AccountEntity benefactor = new AccountEntity();
        AccountEntity beneficiary = new AccountEntity();
        IngestedFileEntity file = new IngestedFileEntity();

        entity.setId(id);
        entity.setExternalRef("EXT-001");
        entity.setTransactionAt(transactionAt);
        entity.setIngestedAt(ingestedAt);
        entity.setType("DEBIT");
        entity.setStatus("PENDING");
        entity.setAmount(new BigDecimal("1500"));
        entity.setCurrency("ARS");
        entity.setBenefactor(benefactor);
        entity.setBeneficiary(beneficiary);
        entity.setFlagged(true);
        entity.setFile(file);

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getExternalRef()).isEqualTo("EXT-001");
        assertThat(entity.getTransactionAt()).isEqualTo(transactionAt);
        assertThat(entity.getIngestedAt()).isEqualTo(ingestedAt);
        assertThat(entity.getType()).isEqualTo("DEBIT");
        assertThat(entity.getStatus()).isEqualTo("PENDING");
        assertThat(entity.getAmount()).isEqualTo(new BigDecimal("1500"));
        assertThat(entity.getCurrency()).isEqualTo("ARS");
        assertThat(entity.getBenefactor()).isSameAs(benefactor);
        assertThat(entity.getBeneficiary()).isSameAs(beneficiary);
        assertThat(entity.isFlagged()).isTrue();
        assertThat(entity.getFile()).isSameAs(file);
    }

    @Test
    void validationWarningEntityGettersAndSetters() {
        ValidationWarningEntity entity = new ValidationWarningEntity();
        UUID id = UUID.randomUUID();
        TransactionEntity transaction = new TransactionEntity();
        Instant createdAt = Instant.parse("2026-07-01T10:15:30Z");

        entity.setId(id);
        entity.setTransaction(transaction);
        entity.setWarningCode("INVALID_AMOUNT");
        entity.setWarningMessage("Amount must be numeric");
        entity.setCreatedAt(createdAt);

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getTransaction()).isSameAs(transaction);
        assertThat(entity.getWarningCode()).isEqualTo("INVALID_AMOUNT");
        assertThat(entity.getWarningMessage()).isEqualTo("Amount must be numeric");
        assertThat(entity.getCreatedAt()).isEqualTo(createdAt);
    }
}
