package com.dina.banking.service;

import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.dto.response.UserResponse;
import org.springframework.data.domain.Pageable;

public interface AdminUserService {

    PageResponse<UserResponse> list(Pageable pageable);

    /** Enables or disables a user. Disabled users lose access immediately, even with a valid token. */
    UserResponse setEnabled(String adminUsername, String username, boolean enabled);
}
