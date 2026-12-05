package com.dina.banking.dto.request;

import com.dina.banking.model.ReviewDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(@NotNull ReviewDecision decision, @Size(max = 500) String note) {
}
