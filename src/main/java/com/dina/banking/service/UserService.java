package com.dina.banking.service;

import com.dina.banking.model.User;

public interface UserService {

    /**
     * Loads the caller named in the JWT and checks they are still enabled.
     * A JWT stays valid until it expires, so this check runs on every request.
     */
    User getActiveUser(String username);
}
