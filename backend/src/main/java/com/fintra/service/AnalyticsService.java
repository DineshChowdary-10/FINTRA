package com.fintra.service;

import com.fintra.dto.analytics.AnalyticsSummaryResponse;
import com.fintra.dto.analytics.CategorySpendResponse;
import com.fintra.dto.analytics.MonthlyCashflowPoint;
import com.fintra.entity.Account;
import com.fintra.entity.Transaction;
import com.fintra.entity.TransactionType;
import com.fintra.repository.AccountRepository;
import com.fintra.repository.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes monthly income/expense summaries, category breakdowns, and 6-month trends.
 */
@Service
public class AnalyticsService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public AnalyticsService(AccountRepository accountRepository, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsSummaryResponse getMonthlySummary(Long userId, String monthYearParam) {
        YearMonth targetMonth = parseMonthOrCurrent(monthYearParam);
        LocalDate start = targetMonth.atDay(1);
        LocalDate end = targetMonth.atEndOfMonth();

        BigDecimal totalBalance = accountRepository.findByUserIdAndArchivedFalseOrderByNameAsc(userId)
                .stream()
                .map(Account::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalIncome = transactionRepository
                .sumAmountByUserAndTypeBetween(userId, TransactionType.INCOME, start, end)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalExpense = transactionRepository
                .sumAmountByUserAndTypeBetween(userId, TransactionType.EXPENSE, start, end)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal netCashflow = totalIncome.subtract(totalExpense).setScale(2, RoundingMode.HALF_UP);

        List<CategorySpendResponse> categoryBreakdown = transactionRepository
                .sumExpenseByCategoryBetween(userId, start, end)
                .stream()
                .map(row -> new CategorySpendResponse(
                        (Long) row[0],
                        (String) row[1],
                        ((BigDecimal) row[2]).setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();

        List<MonthlyCashflowPoint> monthlyTrend = buildSixMonthTrend(userId, targetMonth);

        return new AnalyticsSummaryResponse(
                targetMonth.toString(),
                totalBalance,
                totalIncome,
                totalExpense,
                netCashflow,
                categoryBreakdown,
                monthlyTrend
        );
    }

    private List<MonthlyCashflowPoint> buildSixMonthTrend(Long userId, YearMonth targetMonth) {
        YearMonth windowStartMonth = targetMonth.minusMonths(5);
        LocalDate windowStart = windowStartMonth.atDay(1);
        LocalDate windowEnd = targetMonth.atEndOfMonth();

        Map<YearMonth, BigDecimal[]> buckets = new LinkedHashMap<>();
        for (int i = 0; i < 6; i++) {
            YearMonth m = windowStartMonth.plusMonths(i);
            buckets.put(m, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }

        List<Transaction> windowTransactions = transactionRepository
                .findByUserIdAndTransactionDateBetweenOrderByTransactionDateAsc(userId, windowStart, windowEnd);

        for (Transaction tx : windowTransactions) {
            YearMonth ym = YearMonth.from(tx.getTransactionDate());
            BigDecimal[] pair = buckets.get(ym);
            if (pair == null) continue;

            if (tx.getType() == TransactionType.INCOME) {
                pair[0] = pair[0].add(tx.getAmount());
            } else if (tx.getType() == TransactionType.EXPENSE) {
                pair[1] = pair[1].add(tx.getAmount());
            }
        }

        List<MonthlyCashflowPoint> trend = new ArrayList<>(6);
        for (Map.Entry<YearMonth, BigDecimal[]> entry : buckets.entrySet()) {
            BigDecimal income = entry.getValue()[0].setScale(2, RoundingMode.HALF_UP);
            BigDecimal expense = entry.getValue()[1].setScale(2, RoundingMode.HALF_UP);
            BigDecimal net = income.subtract(expense).setScale(2, RoundingMode.HALF_UP);
            trend.add(new MonthlyCashflowPoint(entry.getKey().toString(), income, expense, net));
        }
        return trend;
    }

    private YearMonth parseMonthOrCurrent(String value) {
        if (value == null || value.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Month must use YYYY-MM format");
        }
    }
}
