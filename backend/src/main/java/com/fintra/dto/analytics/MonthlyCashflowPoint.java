package com.fintra.dto.analytics;

import java.math.BigDecimal;

public record MonthlyCashflowPoint(
        String monthYear,
        BigDecimal income,
        BigDecimal expense,
        BigDecimal net
) {
}
