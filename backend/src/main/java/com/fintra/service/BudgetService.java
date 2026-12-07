package com.fintra.service;

import com.fintra.dto.budget.BudgetRequest;
import com.fintra.dto.budget.BudgetResponse;
import com.fintra.entity.Budget;
import com.fintra.entity.Category;
import com.fintra.entity.CategoryType;
import com.fintra.entity.User;
import com.fintra.exception.ConflictException;
import com.fintra.exception.ResourceNotFoundException;
import com.fintra.repository.BudgetRepository;
import com.fintra.repository.CategoryRepository;
import com.fintra.repository.TransactionRepository;
import com.fintra.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages monthly category spending limits and tracks spent vs. remaining amounts.
 */
@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public BudgetService(
            BudgetRepository budgetRepository,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            UserRepository userRepository
    ) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<BudgetResponse> listBudgets(Long userId, String monthYearParam) {
        YearMonth month = parseMonthOrCurrent(monthYearParam);
        String monthKey = month.toString();
        Map<Long, BigDecimal> spentByCategory = loadSpentByCategory(userId, month);

        return budgetRepository.findByUserIdAndMonthYearOrderByCategoryNameAsc(userId, monthKey)
                .stream()
                .map(b -> toResponse(b, spentByCategory.getOrDefault(b.getCategory().getId(), BigDecimal.ZERO)))
                .toList();
    }

    @Transactional
    public BudgetResponse createBudget(Long userId, BudgetRequest request) {
        YearMonth month = parseMonthOrCurrent(request.monthYear());
        String monthKey = month.toString();

        Category category = findOwnedExpenseCategory(userId, request.categoryId());
        if (budgetRepository.existsByUserIdAndCategoryIdAndMonthYear(userId, category.getId(), monthKey)) {
            throw new ConflictException("A budget for this category and month already exists");
        }

        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        Budget saved = budgetRepository.save(new Budget(
                owner,
                category,
                monthKey,
                request.limitAmount().setScale(2, RoundingMode.HALF_UP)
        ));

        BigDecimal spent = loadSpentByCategory(userId, month)
                .getOrDefault(category.getId(), BigDecimal.ZERO);
        return toResponse(saved, spent);
    }

    @Transactional
    public BudgetResponse updateBudget(Long userId, Long budgetId, BudgetRequest request) {
        Budget budget = budgetRepository.findByIdAndUserId(budgetId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));

        YearMonth month = parseMonthOrCurrent(request.monthYear());
        String monthKey = month.toString();
        Category category = findOwnedExpenseCategory(userId, request.categoryId());

        boolean keyChanged = !budget.getCategory().getId().equals(category.getId())
                || !budget.getMonthYear().equals(monthKey);
        if (keyChanged && budgetRepository.existsByUserIdAndCategoryIdAndMonthYear(userId, category.getId(), monthKey)) {
            throw new ConflictException("A budget for this category and month already exists");
        }

        budget.setCategory(category);
        budget.setMonthYear(monthKey);
        budget.setLimitAmount(request.limitAmount().setScale(2, RoundingMode.HALF_UP));

        Budget saved = budgetRepository.save(budget);
        BigDecimal spent = loadSpentByCategory(userId, month)
                .getOrDefault(category.getId(), BigDecimal.ZERO);
        return toResponse(saved, spent);
    }

    @Transactional
    public void deleteBudget(Long userId, Long budgetId) {
        Budget budget = budgetRepository.findByIdAndUserId(budgetId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));
        budgetRepository.delete(budget);
    }

    private Category findOwnedExpenseCategory(Long userId, Long categoryId) {
        Category category = categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (category.getType() != CategoryType.EXPENSE) {
            throw new IllegalArgumentException("Budgets can only be set on EXPENSE categories");
        }
        return category;
    }

    private Map<Long, BigDecimal> loadSpentByCategory(Long userId, YearMonth month) {
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (Object[] row : transactionRepository.sumExpenseByCategoryBetween(userId, start, end)) {
            Long catId = (Long) row[0];
            BigDecimal sum = (BigDecimal) row[2];
            totals.put(catId, sum.setScale(2, RoundingMode.HALF_UP));
        }
        return totals;
    }

    private BudgetResponse toResponse(Budget budget, BigDecimal spent) {
        BigDecimal limit = budget.getLimitAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal normalizedSpent = spent.setScale(2, RoundingMode.HALF_UP);
        BigDecimal remaining = limit.subtract(normalizedSpent).setScale(2, RoundingMode.HALF_UP);

        double percentUsed = limit.compareTo(BigDecimal.ZERO) > 0
                ? normalizedSpent.multiply(BigDecimal.valueOf(100))
                        .divide(limit, 1, RoundingMode.HALF_UP)
                        .doubleValue()
                : 0.0;

        return new BudgetResponse(
                budget.getId(),
                budget.getCategory().getId(),
                budget.getCategory().getName(),
                budget.getMonthYear(),
                limit,
                normalizedSpent,
                remaining,
                percentUsed,
                normalizedSpent.compareTo(limit) > 0
        );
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
