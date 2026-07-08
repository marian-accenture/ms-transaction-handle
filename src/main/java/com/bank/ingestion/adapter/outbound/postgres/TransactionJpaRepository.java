package com.bank.ingestion.adapter.outbound.postgres;

import com.bank.ingestion.adapter.outbound.postgres.entity.TransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TransactionJpaRepository extends JpaRepository<TransactionEntity, UUID> {

    boolean existsByExternalRef(String externalRef);

    @Query("select t.externalRef from TransactionEntity t where t.externalRef in :externalRefs")
    List<String> findExistingExternalRefs(@Param("externalRefs") Collection<String> externalRefs);
}
