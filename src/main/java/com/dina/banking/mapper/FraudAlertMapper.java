package com.dina.banking.mapper;

import com.dina.banking.dto.response.FraudAlertResponse;
import com.dina.banking.model.FraudAlert;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface FraudAlertMapper {

    @Mapping(target = "transactionReference", source = "transaction.reference")
    @Mapping(target = "transactionType", source = "transaction.type")
    @Mapping(target = "sourceAccount", source = "transaction.sourceAccount.accountNumber")
    @Mapping(target = "targetAccount", source = "transaction.targetAccount.accountNumber")
    @Mapping(target = "amount", source = "transaction.amount")
    @Mapping(target = "rules", expression = "java(alert.ruleCodeList())")
    FraudAlertResponse toResponse(FraudAlert alert);
}
