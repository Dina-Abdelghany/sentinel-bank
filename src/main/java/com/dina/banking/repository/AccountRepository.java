package com.dina.banking.repository;

import com.dina.banking.model.Account;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByAccountNumber(String accountNumber);

    /**
     * SELECT ... FOR UPDATE: other transactions that want this row wait until we commit,
     * so two concurrent withdrawals can never both read the same old balance.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.accountNumber = :accountNumber")
    Optional<Account> findByAccountNumberForUpdate(@Param("accountNumber") String accountNumber);

    List<Account> findByOwnerIdOrderByCreatedAtAsc(Long ownerId);

    long countByOwnerId(Long ownerId);

    boolean existsByAccountNumber(String accountNumber);
}
