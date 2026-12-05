package com.dina.banking.integration;

import com.dina.banking.dto.request.TransferRequest;
import com.dina.banking.dto.response.TransactionResult;
import com.dina.banking.exception.ApiException;
import com.dina.banking.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fires many requests at the same accounts at the same moment and checks the invariants the
 * locking strategy promises: no overdraft, no lost update, no deadlock, no double spend.
 */
class ConcurrencyIntegrationTest extends IntegrationTestSupport {

    private static final int THREADS = 20;

    @Autowired
    private TransactionService transactionService;

    @Test
    void parallelWithdrawalsNeverOverdrawTheAccount() throws Exception {
        String username = uniqueUsername();
        String token = newCustomer(username);
        String account = openAccount(token);
        deposit(token, account, "1000.00");

        Map<String, AtomicInteger> outcomes = runConcurrently(THREADS, i ->
                transactionService.withdraw(username, account, new BigDecimal("100.00"), null));

        // 1000 / 100 = exactly 10 can succeed, whatever order the threads run in.
        assertThat(outcomes.get("OK")).hasValue(10);
        assertThat(outcomes.get("INSUFFICIENT_FUNDS")).hasValue(10);
        assertThat(balance(token, account)).isEqualByComparingTo("0.00");
    }

    @Test
    void oppositeTransfersAtTheSameTimeDoNotDeadlock() throws Exception {
        String alice = uniqueUsername();
        String bob = uniqueUsername();
        String aliceToken = newCustomer(alice);
        String bobToken = newCustomer(bob);
        String aliceAccount = openAccount(aliceToken);
        String bobAccount = openAccount(bobToken);
        deposit(aliceToken, aliceAccount, "1000.00");
        deposit(bobToken, bobAccount, "1000.00");

        // Half the threads send A→B, the other half B→A. Without ordered locking this deadlocks.
        Map<String, AtomicInteger> outcomes = runConcurrently(THREADS, i -> i % 2 == 0
                ? transactionService.transfer(alice, new TransferRequest(aliceAccount, bobAccount, new BigDecimal("10.00")), null)
                : transactionService.transfer(bob, new TransferRequest(bobAccount, aliceAccount, new BigDecimal("10.00")), null));

        assertThat(outcomes.get("OK")).hasValue(THREADS);
        assertThat(balance(aliceToken, aliceAccount)).isEqualByComparingTo("1000.00");
        assertThat(balance(bobToken, bobAccount)).isEqualByComparingTo("1000.00");
    }

    @Test
    void sameIdempotencyKeyInParallelMovesMoneyOnce() throws Exception {
        String username = uniqueUsername();
        String token = newCustomer(username);
        String from = openAccount(token);
        String to = openAccount(token);
        deposit(token, from, "1000.00");
        TransferRequest request = new TransferRequest(from, to, new BigDecimal("250.00"));
        List<String> references = Collections.synchronizedList(new ArrayList<>());

        Map<String, AtomicInteger> outcomes = runConcurrently(10, i -> {
            TransactionResult result = transactionService.transfer(username, request, "double-click-key");
            references.add(result.transaction().reference());
            return result;
        });

        assertThat(outcomes.get("OK")).hasValue(10);
        assertThat(references).hasSize(10).containsOnly(references.get(0));
        assertThat(balance(token, from)).isEqualByComparingTo("750.00");
        assertThat(balance(token, to)).isEqualByComparingTo("250.00");
    }

    // ------------------------------------------------------------ harness

    private interface Task {
        Object run(int index) throws Exception;
    }

    /**
     * Starts all tasks at the same instant and counts outcomes: "OK" for success,
     * otherwise the error code. A deadlock shows up as a timeout and fails the test.
     */
    private Map<String, AtomicInteger> runConcurrently(int count, Task task) throws Exception {
        Map<String, AtomicInteger> outcomes = new ConcurrentHashMap<>();
        outcomes.put("OK", new AtomicInteger());
        outcomes.put("INSUFFICIENT_FUNDS", new AtomicInteger());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int index = i;
                Callable<Void> callable = () -> {
                    start.await();
                    try {
                        task.run(index);
                        outcomes.get("OK").incrementAndGet();
                    } catch (ApiException ex) {
                        outcomes.computeIfAbsent(ex.getCode(), code -> new AtomicInteger()).incrementAndGet();
                    }
                    return null;
                };
                futures.add(pool.submit(callable));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        return outcomes;
    }
}
