package com.bank.ingestion.adapter.outbound.postgres;

import com.bank.ingestion.adapter.outbound.postgres.entity.AccountEntity;
import com.bank.ingestion.domain.model.Account;
import com.bank.ingestion.domain.port.outbound.AccountRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Component
public class AccountPostgresAdapter implements AccountRepository {

    private final AccountJpaRepository accountJpaRepository;

    public AccountPostgresAdapter(AccountJpaRepository accountJpaRepository) {
        this.accountJpaRepository = accountJpaRepository;
    }

    @Override
    public Account save(Account account) {
        AccountEntity saved = accountJpaRepository.save(toEntity(account));
        accountJpaRepository.flush();
        return toDomain(saved);
    }

    @Override
    public List<Account> saveAll(List<Account> accounts) {
        if (accounts.isEmpty()) {
            return List.of();
        }
        List<AccountEntity> saved = accountJpaRepository.saveAll(accounts.stream().map(this::toEntity).toList());
        accountJpaRepository.flush();
        return saved.stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<Account> findByCbu(String cbu) {
        return accountJpaRepository.findByCbu(cbu).map(this::toDomain);
    }

    @Override
    public List<Account> findByCbuIn(Collection<String> cbus) {
        if (cbus.isEmpty()) {
            return List.of();
        }
        return accountJpaRepository.findByCbuIn(cbus).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByCbu(String cbu) {
        return accountJpaRepository.existsByCbu(cbu);
    }

    private AccountEntity toEntity(Account account) {
        Instant now = Instant.now();
        AccountEntity entity = new AccountEntity();
        entity.setId(account.getId());
        entity.setCbu(account.getCbu());
        entity.setCuit(account.getCuit());
        entity.setHolderName(account.getHolderName());
        entity.setActive(account.isActive());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return entity;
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
