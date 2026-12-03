package com.fintra.service;

import com.fintra.dto.auth.AuthResponse;
import com.fintra.dto.auth.LoginRequest;
import com.fintra.dto.auth.RegisterRequest;
import com.fintra.dto.auth.UserResponse;
import com.fintra.entity.Category;
import com.fintra.entity.CategoryType;
import com.fintra.entity.User;
import com.fintra.exception.ConflictException;
import com.fintra.exception.ResourceNotFoundException;
import com.fintra.repository.CategoryRepository;
import com.fintra.repository.UserRepository;
import com.fintra.security.FintraUserPrincipal;
import com.fintra.security.JwtService;
import java.util.List;
import java.util.Locale;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles user registration, credential verification, JWT issuance, and profile retrieval.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        User user = userRepository.save(new User(request.fullName().trim(), normalizedEmail, encodedPassword));
        seedStarterCategories(user);

        FintraUserPrincipal principal = new FintraUserPrincipal(user);
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), UserResponse.from(user));
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        FintraUserPrincipal principal = (FintraUserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        return UserResponse.from(user);
    }

    private void seedStarterCategories(User user) {
        List<Category> starterCategories = List.of(
                new Category(user, "Salary", CategoryType.INCOME),
                new Category(user, "Freelance", CategoryType.INCOME),
                new Category(user, "Other Income", CategoryType.INCOME),
                new Category(user, "Food & Dining", CategoryType.EXPENSE),
                new Category(user, "Rent & Utilities", CategoryType.EXPENSE),
                new Category(user, "Transportation", CategoryType.EXPENSE),
                new Category(user, "Shopping", CategoryType.EXPENSE),
                new Category(user, "Healthcare", CategoryType.EXPENSE),
                new Category(user, "Entertainment", CategoryType.EXPENSE)
        );
        categoryRepository.saveAll(starterCategories);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
