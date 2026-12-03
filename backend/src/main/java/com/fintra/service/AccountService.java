package com.fintra.service;

import com.fintra.dto.account.AccountRequest;
import com.fintra.dto.account.AccountResponse;
import com.fintra.dto.account.AccountUpdateRequest;
import com.fintra.entity.Account;
import com.fintra.entity.User;
import com.fintra.exception.ConflictException;
import com.fintra.exception.ResourceNotFoundException;
import com.fintra.repository.AccountRepository;
import com.fintra.repository.UserRepository;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages financial accounts owned by the authenticated user.
 */
@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;

    public AccountService(AccountRepository accountRepository, UserRepository userRepository) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts(Long userId, boolean includeArchived) {
        List<Account> accounts = includeArchived
                ? accountRepository.findByUserIdOrderByArchivedAscNameAsc(userId)
                : accountRepository.findByUserIdAndArchivedFalseOrderByNameAsc(userId);
        return accounts.stream().map(AccountResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long userId, Long accountId) {
        return AccountResponse.from(findOwnedAccount(userId, accountId));
    }

    @Transactional
    public AccountResponse createAccount(Long userId, AccountRequest request) {
        String trimmedName = request.name().trim();
        if (accountRepository.existsByUserIdAndNameIgnoreCase(userId, trimmedName)) {
            throw new ConflictException("An account with this name already exists");
        }

        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        String currency = normalizeCurrency(request.currency());
        Account account = new Account(
                owner,
                trimmedName,
                request.type(),
                request.initialBalance().setScale(2, RoundingMode.HALF_UP),
                currency
        );
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse updateAccount(Long userId, Long accountId, AccountUpdateRequest request) {
        Account account = findOwnedAccount(userId, accountId);
        String trimmedName = request.name().trim();

        if (!account.getName().equalsIgnoreCase(trimmedName)
                && accountRepository.existsByUserIdAndNameIgnoreCase(userId, trimmedName)) {
            throw new ConflictException("An account with this name already exists");
        }

        account.setName(trimmedName);
        account.setType(request.type());
        if (request.currency() != null && !request.currency().isBlank()) {
            account.setCurrency(normalizeCurrency(request.currency()));
        }
        if (request.archived() != null) {
            account.setArchived(request.archived());
        }

        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse archiveAccount(Long userId, Long accountId) {
        Account account = findOwnedAccount(userId, accountId);
        account.setArchived(true);
        return AccountResponse.from(accountRepository.save(account));
    }

    private Account findOwnedAccount(Long userId, Long accountId) {
        return accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    private String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return "USD";
        }
        return currency.trim().toUpperCase(Locale.ROOT);
    }
}
