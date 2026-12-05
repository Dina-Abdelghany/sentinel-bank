package com.dina.banking.mapper;

import com.dina.banking.dto.response.TransactionResponse;
import com.dina.banking.model.Transaction;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface TransactionMapper {

    @Mapping(target = "sourceAccount", source = "sourceAccount.accountNumber")
    @Mapping(target = "targetAccount", source = "targetAccount.accountNumber")
    TransactionResponse toResponse(Transaction transaction);
}
