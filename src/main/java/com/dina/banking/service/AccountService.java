package com.dina.banking.service;

import com.dina.banking.dto.response.AccountResponse;
import com.dina.banking.model.Account;
import com.dina.banking.model.User;

import java.util.List;

public interface AccountService {

    /** Opens a new account for the caller (limited per customer). */
    AccountResponse open(String username);

    List<AccountResponse> listMine(String username);

    AccountResponse get(String username, String accountNumber);

    AccountResponse freeze(String adminUsername, String accountNumber);

    AccountResponse unfreeze(String adminUsername, String accountNumber);

    /** Returns the account if the caller owns it or is an admin; otherwise behaves as "not found". */
    Account getAccessible(User caller, String accountNumber);
}
