package com.bank.ingestion.adapter.outbound.postgres;

import com.bank.ingestion.adapter.outbound.postgres.entity.AccountEntity;
import com.bank.ingestion.domain.model.Account;
import com.bank.ingestion.domain.port.outbound.AccountRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;

@Component
public class AccountPostgresAdapter implements AccountRepository {

    private final AccountJpaRepository accountJpaRepository;

    public AccountPostgresAdapter(AccountJpaRepository accountJpaRepository) {
        this.accountJpaRepository = accountJpaRepository;
    }

    @Override
    public Account save(Account account) {
        AccountEntity entity = new AccountEntity();
        entity.setId(account.getId());
        entity.setCbu(account.getCbu());
        entity.setCuit(account.getCuit());
        entity.setHolderName(account.getHolderName());
        entity.setActive(account.isActive());
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        return toDomain(accountJpaRepository.save(entity));
    }

    @Override
    public Optional<Account> findByCbu(String cbu) {
        return accountJpaRepository.findByCbu(cbu).map(this::toDomain);
    }

    @Override
    public boolean existsByCbu(String cbu) {
        return accountJpaRepository.existsByCbu(cbu);
    }

    private Account toDomain(AccountEntity entity) {
        Account account = new Account();
        account.setId(entity.getId());
        account.setCbu(entity.getCbu());
        account.setCuit(entity.getCuit());
        account.setHolderName(entity.getHolderName());
        account.setActive(entity.isActive());
        return account;
    }
}
