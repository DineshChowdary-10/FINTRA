package com.fintra.dto.analytics;

import java.math.BigDecimal;
import java.util.List;

public record AnalyticsSummaryResponse(
        String monthYear,
        BigDecimal totalBalance,
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal netCashflow,
        List<CategorySpendResponse> categoryBreakdown,
        List<MonthlyCashflowPoint> monthlyTrend
) {
}
