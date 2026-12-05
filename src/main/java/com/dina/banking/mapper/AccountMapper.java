package com.dina.banking.mapper;

import com.dina.banking.dto.response.AccountResponse;
import com.dina.banking.model.Account;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface AccountMapper {

    @Mapping(target = "ownerUsername", source = "owner.username")
    AccountResponse toResponse(Account account);
}
