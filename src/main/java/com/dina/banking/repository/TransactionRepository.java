package com.dina.banking.repository;

import com.dina.banking.model.Transaction;
import com.dina.banking.model.TransactionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByReference(String reference);

    Optional<Transaction> findByInitiatedByIdAndIdempotencyKey(Long userId, String idempotencyKey);

    @Query(value = """
            select t from Transaction t
            left join t.sourceAccount s
            left join t.targetAccount g
            where s.id = :accountId or g.id = :accountId
            """,
            countQuery = """
            select count(t) from Transaction t
            left join t.sourceAccount s
            left join t.targetAccount g
            where s.id = :accountId or g.id = :accountId
            """)
    Page<Transaction> findByAccount(@Param("accountId") Long accountId, Pageable pageable);

    /** Number of completed outgoing movements (withdrawals and transfers) since a point in time. */
    @Query("""
            select count(t) from Transaction t
            where t.sourceAccount.id = :accountId and t.status = :status and t.createdAt >= :since
            """)
    long countOutgoingSince(@Param("accountId") Long accountId,
                            @Param("status") TransactionStatus status,
                            @Param("since") Instant since);

    /** Total completed outgoing amount since a point in time, or null when there is none. */
    @Query("""
            select sum(t.amount) from Transaction t
            where t.sourceAccount.id = :accountId and t.status = :status and t.createdAt >= :since
            """)
    BigDecimal sumOutgoingSince(@Param("accountId") Long accountId,
                                @Param("status") TransactionStatus status,
                                @Param("since") Instant since);
}
