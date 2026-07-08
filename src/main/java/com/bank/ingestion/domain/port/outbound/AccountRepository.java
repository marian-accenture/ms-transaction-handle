package com.bank.ingestion.domain.port.outbound;

import com.bank.ingestion.domain.model.Account;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AccountRepository {

    Account save(Account account);

    List<Account> saveAll(List<Account> accounts);

    Optional<Account> findByCbu(String cbu);

    List<Account> findByCbuIn(Collection<String> cbus);

    boolean existsByCbu(String cbu);
}
