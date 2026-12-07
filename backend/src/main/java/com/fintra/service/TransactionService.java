package com.fintra.service;

import com.fintra.dto.common.PagedResponse;
import com.fintra.dto.transaction.TransactionRequest;
import com.fintra.dto.transaction.TransactionResponse;
import com.fintra.entity.Account;
import com.fintra.entity.Category;
import com.fintra.entity.CategoryType;
import com.fintra.entity.Transaction;
import com.fintra.entity.TransactionType;
import com.fintra.entity.User;
import com.fintra.exception.ResourceNotFoundException;
import com.fintra.repository.AccountRepository;
import com.fintra.repository.CategoryRepository;
import com.fintra.repository.TransactionRepository;
import com.fintra.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles income, expense, and transfer transactions with atomic account balance updates.
 */
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    public TransactionService(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository
    ) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PagedResponse<TransactionResponse> listTransactions(
            Long userId,
            TransactionType type,
            Long accountId,
            Long categoryId,
            LocalDate startDate,
            LocalDate endDate,
            int page,
            int size
    ) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date");
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<TransactionResponse> result = transactionRepository
                .findFiltered(userId, type, accountId, categoryId, startDate, endDate, PageRequest.of(safePage, safeSize))
                .map(TransactionResponse::from);
        return PagedResponse.from(result);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(Long userId, Long transactionId) {
        Transaction tx = findOwnedTransaction(userId, transactionId);
        return TransactionResponse.from(tx);
    }

    @Transactional
    public TransactionResponse createTransaction(Long userId, TransactionRequest request) {
        validateRequestShape(request);
        BigDecimal scaledAmount = request.amount().setScale(2, RoundingMode.HALF_UP);

        Map<Long, Account> lockedAccounts = lockAccountsInOrder(
                userId,
                request.accountId(),
                request.targetAccountId(),
                null,
                null
        );

        Account source = lockedAccounts.get(request.accountId());
        Account target = request.targetAccountId() != null ? lockedAccounts.get(request.targetAccountId()) : null;
        ensureActiveAccount(source);
        if (target != null) {
            ensureActiveAccount(target);
            ensureMatchingCurrency(source, target);
        }

        Category category = resolveAndValidateCategory(userId, request.type(), request.categoryId());
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        applyBalanceEffect(request.type(), source, target, scaledAmount);
        saveAccounts(lockedAccounts);

        Transaction tx = new Transaction(
                owner,
                source,
                target,
                category,
                request.type(),
                scaledAmount,
                normalizeDescription(request.description()),
                request.transactionDate()
        );
        return TransactionResponse.from(transactionRepository.save(tx));
    }

    @Transactional
    public TransactionResponse updateTransaction(Long userId, Long transactionId, TransactionRequest request) {
        validateRequestShape(request);
        Transaction existing = findOwnedTransaction(userId, transactionId);
        BigDecimal newAmount = request.amount().setScale(2, RoundingMode.HALF_UP);

        Map<Long, Account> lockedAccounts = lockAccountsInOrder(
                userId,
                existing.getAccount().getId(),
                existing.getTargetAccount() != null ? existing.getTargetAccount().getId() : null,
                request.accountId(),
                request.targetAccountId()
        );

        Account oldSource = lockedAccounts.get(existing.getAccount().getId());
        Account oldTarget = existing.getTargetAccount() != null
                ? lockedAccounts.get(existing.getTargetAccount().getId())
                : null;
        reverseBalanceEffect(existing.getType(), oldSource, oldTarget, existing.getAmount());

        Account newSource = lockedAccounts.get(request.accountId());
        Account newTarget = request.targetAccountId() != null ? lockedAccounts.get(request.targetAccountId()) : null;
        ensureActiveAccount(newSource);
        if (newTarget != null) {
            ensureActiveAccount(newTarget);
            ensureMatchingCurrency(newSource, newTarget);
        }

        Category category = resolveAndValidateCategory(userId, request.type(), request.categoryId());
        applyBalanceEffect(request.type(), newSource, newTarget, newAmount);
        saveAccounts(lockedAccounts);

        existing.setAccount(newSource);
        existing.setTargetAccount(newTarget);
        existing.setCategory(category);
        existing.setType(request.type());
        existing.setAmount(newAmount);
        existing.setDescription(normalizeDescription(request.description()));
        existing.setTransactionDate(request.transactionDate());

        return TransactionResponse.from(transactionRepository.save(existing));
    }

    @Transactional
    public void deleteTransaction(Long userId, Long transactionId) {
        Transaction existing = findOwnedTransaction(userId, transactionId);

        Map<Long, Account> lockedAccounts = lockAccountsInOrder(
                userId,
                existing.getAccount().getId(),
                existing.getTargetAccount() != null ? existing.getTargetAccount().getId() : null,
                null,
                null
        );

        Account source = lockedAccounts.get(existing.getAccount().getId());
        Account target = existing.getTargetAccount() != null
                ? lockedAccounts.get(existing.getTargetAccount().getId())
                : null;
        reverseBalanceEffect(existing.getType(), source, target, existing.getAmount());
        saveAccounts(lockedAccounts);

        transactionRepository.delete(existing);
    }

    private Transaction findOwnedTransaction(Long userId, Long transactionId) {
        return transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
    }

    private Map<Long, Account> lockAccountsInOrder(Long userId, Long... ids) {
        Set<Long> orderedIds = new TreeSet<>();
        for (Long id : ids) {
            if (id != null) {
                orderedIds.add(id);
            }
        }
        Map<Long, Account> result = new LinkedHashMap<>();
        for (Long id : orderedIds) {
            Account account = accountRepository.findByIdAndUserIdForUpdate(id, userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
            result.put(id, account);
        }
        return result;
    }

    private void saveAccounts(Map<Long, Account> accounts) {
        accountRepository.saveAll(accounts.values());
    }

    private void validateRequestShape(TransactionRequest request) {
        if (request.type() == TransactionType.TRANSFER) {
            if (request.targetAccountId() == null) {
                throw new IllegalArgumentException("Target account is required for transfers");
            }
            if (request.accountId().equals(request.targetAccountId())) {
                throw new IllegalArgumentException("Source and target accounts must be different");
            }
            if (request.categoryId() != null) {
                throw new IllegalArgumentException("Transfers cannot specify a category");
            }
        } else {
            if (request.targetAccountId() != null) {
                throw new IllegalArgumentException("Target account is only allowed for transfers");
            }
            if (request.categoryId() == null) {
                throw new IllegalArgumentException("Category is required for income and expense transactions");
            }
        }
    }

    private Category resolveAndValidateCategory(Long userId, TransactionType txType, Long categoryId) {
        if (txType == TransactionType.TRANSFER) {
            return null;
        }
        Category category = categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        CategoryType expected = txType == TransactionType.INCOME ? CategoryType.INCOME : CategoryType.EXPENSE;
        if (category.getType() != expected) {
            throw new IllegalArgumentException("Category type must match transaction type (" + expected + ")");
        }
        return category;
    }

    private void ensureActiveAccount(Account account) {
        if (account.isArchived()) {
            throw new IllegalArgumentException("Cannot record transactions on an archived account");
        }
    }

    private void ensureMatchingCurrency(Account source, Account target) {
        if (!source.getCurrency().equalsIgnoreCase(target.getCurrency())) {
            throw new IllegalArgumentException("Transfers between different currencies are not supported yet");
        }
    }

    private void applyBalanceEffect(TransactionType type, Account source, Account target, BigDecimal amount) {
        switch (type) {
            case INCOME -> source.setBalance(source.getBalance().add(amount));
            case EXPENSE -> source.setBalance(source.getBalance().subtract(amount));
            case TRANSFER -> {
                source.setBalance(source.getBalance().subtract(amount));
                target.setBalance(target.getBalance().add(amount));
            }
        }
    }

    private void reverseBalanceEffect(TransactionType type, Account source, Account target, BigDecimal amount) {
        switch (type) {
            case INCOME -> source.setBalance(source.getBalance().subtract(amount));
            case EXPENSE -> source.setBalance(source.getBalance().add(amount));
            case TRANSFER -> {
                source.setBalance(source.getBalance().add(amount));
                if (target != null) {
                    target.setBalance(target.getBalance().subtract(amount));
                }
            }
        }
    }

    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
