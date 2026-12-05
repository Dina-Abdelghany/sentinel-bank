package com.dina.banking.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TransactionFlowIntegrationTest extends IntegrationTestSupport {

    @Test
    void depositWithdrawAndTransferUpdateBalancesAndHistory() throws Exception {
        String alice = newCustomer();
        String bob = newCustomer();
        String aliceAccount = openAccount(alice);
        String bobAccount = openAccount(bob);

        deposit(alice, aliceAccount, "1000.00");
        mvc.perform(json(auth(post("/api/accounts/{n}/withdrawals", aliceAccount), alice), """
                        {"amount":150.50}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("WITHDRAWAL"));
        transfer(alice, aliceAccount, bobAccount, "300.00", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.sourceAccount").value(aliceAccount))
                .andExpect(jsonPath("$.targetAccount").value(bobAccount));

        assertThat(balance(alice, aliceAccount)).isEqualByComparingTo("549.50");
        assertThat(balance(bob, bobAccount)).isEqualByComparingTo("300.00");

        mvc.perform(auth(get("/api/accounts/{n}/transactions", aliceAccount), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                // newest first
                .andExpect(jsonPath("$.content[0].type").value("TRANSFER"))
                .andExpect(jsonPath("$.content[2].type").value("DEPOSIT"));
    }

    @Test
    void cannotMoveMoneyFromSomeoneElsesAccount() throws Exception {
        String victim = newCustomer();
        String attacker = newCustomer();
        String victimAccount = openAccount(victim);
        String attackerAccount = openAccount(attacker);
        deposit(victim, victimAccount, "500.00");

        // Looks exactly like a non-existent account, so account numbers can't be probed.
        transfer(attacker, victimAccount, attackerAccount, "100.00", null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        mvc.perform(auth(get("/api/accounts/{n}", victimAccount), attacker))
                .andExpect(status().isNotFound());

        assertThat(balance(victim, victimAccount)).isEqualByComparingTo("500.00");
    }

    @Test
    void rejectsTransfersThatBreakBusinessRules() throws Exception {
        String token = newCustomer();
        String first = openAccount(token);
        String second = openAccount(token);
        deposit(token, first, "50.00");

        transfer(token, first, second, "50.01", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));
        transfer(token, first, first, "10.00", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SAME_ACCOUNT_TRANSFER"));
        transfer(token, first, second, "10.001", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
        transfer(token, first, second, "-5", null)
                .andExpect(status().isBadRequest());
    }

    @Test
    void retryWithSameIdempotencyKeyMovesMoneyOnlyOnce() throws Exception {
        String token = newCustomer();
        String from = openAccount(token);
        String to = openAccount(token);
        deposit(token, from, "1000.00");
        String key = UUID.randomUUID().toString();

        String firstReference = read(transfer(token, from, to, "200.00", key)
                .andExpect(status().isCreated()), "$.reference");
        String retryReference = read(transfer(token, from, to, "200.00", key)
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true")), "$.reference");

        assertThat(retryReference).isEqualTo(firstReference);
        assertThat(balance(token, from)).isEqualByComparingTo("800.00");
        assertThat(balance(token, to)).isEqualByComparingTo("200.00");
    }

    @Test
    void idempotencyKeyCannotBeReusedForADifferentRequest() throws Exception {
        String token = newCustomer();
        String from = openAccount(token);
        String to = openAccount(token);
        deposit(token, from, "1000.00");
        String key = UUID.randomUUID().toString();

        transfer(token, from, to, "200.00", key).andExpect(status().isCreated());
        transfer(token, from, to, "999.00", key)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void highAmountTransferIsBlockedRecordedAndSentForReview() throws Exception {
        String token = newCustomer();
        String from = openAccount(token);
        String to = openAccount(token);
        deposit(token, from, "20000.00");

        String reference = read(transfer(token, from, to, "15000.00", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("FRAUD_SUSPECTED"))
                .andExpect(jsonPath("$.rules", contains("HIGH_AMOUNT"))), "$.transactionReference");

        // No money moved...
        assertThat(balance(token, from)).isEqualByComparingTo("20000.00");
        assertThat(balance(token, to)).isEqualByComparingTo("0.00");
        // ...but the attempt was kept as evidence despite the exception.
        mvc.perform(auth(get("/api/transactions/{r}", reference), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));

        String admin = newAdmin();
        mvc.perform(auth(get("/api/admin/fraud-alerts").param("status", "OPEN").param("size", "100"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].transactionReference", hasItem(reference)));
        mvc.perform(auth(get("/api/admin/audit-logs").param("action", "TRANSACTION_BLOCKED").param("size", "200"), admin))
                .andExpect(jsonPath("$.content[*].targetRef", hasItem(reference)));
    }

    @Test
    void confirmingAFraudAlertFreezesTheSourceAccount() throws Exception {
        String token = newCustomer();
        String from = openAccount(token);
        String to = openAccount(token);
        deposit(token, from, "30000.00");
        String reference = read(transfer(token, from, to, "12000.00", null)
                .andExpect(status().isUnprocessableEntity()), "$.transactionReference");

        String admin = newAdmin();
        String alerts = mvc.perform(auth(get("/api/admin/fraud-alerts").param("size", "200"), admin))
                .andReturn().getResponse().getContentAsString();
        List<Object> ids = JsonPath.read(alerts, "$.content[?(@.transactionReference == '" + reference + "')].id");
        assertThat(ids).hasSize(1);
        String alertId = ids.get(0).toString();

        mvc.perform(json(auth(post("/api/admin/fraud-alerts/{id}/review", alertId), admin), """
                        {"decision":"CONFIRM","note":"Customer confirmed they did not send this"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        transfer(token, from, to, "10.00", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVE"));

        // An alert can only be decided once.
        mvc.perform(json(auth(post("/api/admin/fraud-alerts/{id}/review", alertId), admin), """
                        {"decision":"DISMISS"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALERT_ALREADY_REVIEWED"));
    }

    @Test
    void customerCanOpenAtMostThreeAccounts() throws Exception {
        String token = newCustomer();
        openAccount(token);
        openAccount(token);
        openAccount(token);

        mvc.perform(auth(post("/api/accounts"), token))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LIMIT_REACHED"));
    }
}
