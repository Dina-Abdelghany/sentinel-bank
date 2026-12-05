package com.dina.banking.service.impl;

import com.dina.banking.dto.response.PageResponse;
import com.dina.banking.dto.response.UserResponse;
import com.dina.banking.exception.BusinessRuleException;
import com.dina.banking.exception.NotFoundException;
import com.dina.banking.mapper.UserMapper;
import com.dina.banking.model.AuditAction;
import com.dina.banking.model.User;
import com.dina.banking.repository.UserRepository;
import com.dina.banking.service.AdminUserService;
import com.dina.banking.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final AuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(Pageable pageable) {
        return PageResponse.from(userRepository.findAll(pageable).map(userMapper::toResponse));
    }

    @Override
    @Transactional
    public UserResponse setEnabled(String adminUsername, String username, boolean enabled) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User", username));
        if (user.getUsername().equals(adminUsername)) {
            throw new BusinessRuleException("CANNOT_CHANGE_SELF", "Admins cannot enable or disable themselves");
        }
        if (enabled) {
            user.enable();
        } else {
            user.disable();
        }
        auditService.record(enabled ? AuditAction.USER_ENABLED : AuditAction.USER_DISABLED, adminUsername, username, null);
        return userMapper.toResponse(user);
    }
}
