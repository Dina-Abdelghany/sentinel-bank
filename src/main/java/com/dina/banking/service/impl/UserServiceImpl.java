package com.dina.banking.service.impl;

import com.dina.banking.exception.ForbiddenException;
import com.dina.banking.exception.NotFoundException;
import com.dina.banking.model.User;
import com.dina.banking.repository.UserRepository;
import com.dina.banking.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    /**
     * Resolves the caller from the JWT subject. A token stays valid until it expires,
     * so disabled users are rejected here on every request, not only at login.
     */
    @Override
    @Transactional(readOnly = true)
    public User getActiveUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User", username));
        if (!user.isEnabled()) {
            throw new ForbiddenException("USER_DISABLED", "This user has been disabled");
        }
        return user;
    }
}
