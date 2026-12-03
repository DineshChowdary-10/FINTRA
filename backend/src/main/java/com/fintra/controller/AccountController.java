package com.fintra.controller;

import com.fintra.dto.account.AccountRequest;
import com.fintra.dto.account.AccountResponse;
import com.fintra.dto.account.AccountUpdateRequest;
import com.fintra.security.FintraUserPrincipal;
import com.fintra.service.AccountService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for managing financial accounts owned by the authenticated user.
 */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public ResponseEntity<List<AccountResponse>> listAccounts(
            @AuthenticationPrincipal FintraUserPrincipal principal,
            @RequestParam(defaultValue = "false") boolean includeArchived) {
        return ResponseEntity.ok(accountService.listAccounts(principal.getId(), includeArchived));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getAccount(
            @AuthenticationPrincipal FintraUserPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(accountService.getAccount(principal.getId(), id));
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @AuthenticationPrincipal FintraUserPrincipal principal,
            @Valid @RequestBody AccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountService.createAccount(principal.getId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AccountResponse> updateAccount(
            @AuthenticationPrincipal FintraUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody AccountUpdateRequest request) {
        return ResponseEntity.ok(accountService.updateAccount(principal.getId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<AccountResponse> archiveAccount(
            @AuthenticationPrincipal FintraUserPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(accountService.archiveAccount(principal.getId(), id));
    }
}
