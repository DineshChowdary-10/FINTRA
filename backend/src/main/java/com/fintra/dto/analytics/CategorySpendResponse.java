package com.fintra.dto.analytics;

import java.math.BigDecimal;

public record CategorySpendResponse(
        Long categoryId,
        String categoryName,
        BigDecimal amount
) {
}
