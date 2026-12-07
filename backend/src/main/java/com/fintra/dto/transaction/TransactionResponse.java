package com.fintra.dto.transaction;

import com.fintra.entity.Transaction;
import com.fintra.entity.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record TransactionResponse(
        Long id,
        Long accountId,
        String accountName,
        String accountCurrency,
        Long targetAccountId,
        String targetAccountName,
        Long categoryId,
        String categoryName,
        TransactionType type,
        BigDecimal amount,
        String description,
        LocalDate transactionDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static TransactionResponse from(Transaction tx) {
        return new TransactionResponse(
                tx.getId(),
                tx.getAccount().getId(),
                tx.getAccount().getName(),
                tx.getAccount().getCurrency(),
                tx.getTargetAccount() != null ? tx.getTargetAccount().getId() : null,
                tx.getTargetAccount() != null ? tx.getTargetAccount().getName() : null,
                tx.getCategory() != null ? tx.getCategory().getId() : null,
                tx.getCategory() != null ? tx.getCategory().getName() : null,
                tx.getType(),
                tx.getAmount(),
                tx.getDescription(),
                tx.getTransactionDate(),
                tx.getCreatedAt(),
                tx.getUpdatedAt()
        );
    }
}
