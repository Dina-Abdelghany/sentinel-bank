package com.dina.banking.mapper;

import com.dina.banking.dto.response.UserResponse;
import com.dina.banking.model.User;
import org.mapstruct.Mapper;

@Mapper
public interface UserMapper {

    UserResponse toResponse(User user);
}
