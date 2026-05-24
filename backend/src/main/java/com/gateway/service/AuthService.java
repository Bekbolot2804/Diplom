package com.gateway.service;

import com.gateway.domain.Account;
import com.gateway.domain.User;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.UserRepository;
import com.gateway.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;

@Service
public class AuthService {

    /** ИАФ.4 (ФСТЭК): минимум 8 символов, хотя бы одна цифра и один спецсимвол */
    private static final Pattern PASSWORD_POLICY =
            Pattern.compile("^(?=.*[0-9])(?=.*[^a-zA-Z0-9]).{8,}$");

    /** ИАФ.2: максимальное число неудачных попыток до блокировки */
    private static final int MAX_FAILED_ATTEMPTS = 5;

    /** ИАФ.2: длительность блокировки аккаунта — 15 минут */
    private static final int LOCK_DURATION_MINUTES = 15;

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public User register(String email, String password) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("email_taken");
        }
        validatePasswordPolicy(password);

        var u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setRole("USER");
        u = userRepository.save(u);

        var acc = new Account();
        acc.setUserId(u.getId());
        acc.setBalance(new java.math.BigDecimal("10000.00"));
        acc.setCurrency("USD");
        accountRepository.save(acc);
        return u;
    }

    @Transactional
    public String login(String email, String password) {
        var u = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("bad_credentials"));

        // ИАФ.2: проверка блокировки
        if (u.isLocked()) {
            throw new IllegalStateException("account_locked");
        }

        if (!passwordEncoder.matches(password, u.getPasswordHash())) {
            int attempts = u.getFailedAttempts() + 1;
            u.setFailedAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                u.setLockedUntil(Instant.now().plus(LOCK_DURATION_MINUTES, ChronoUnit.MINUTES));
            }
            userRepository.save(u);
            throw new IllegalArgumentException("bad_credentials");
        }

        // Успешный вход — сброс счётчика
        u.setFailedAttempts(0);
        u.setLockedUntil(null);
        userRepository.save(u);

        return jwtService.createToken(u.getEmail(), u.getRole());
    }

    /**
     * ИАФ.4 (ФСТЭК Приказ N 239): политика паролей.
     * Минимум 8 символов, обязательны цифра и спецсимвол.
     */
    private void validatePasswordPolicy(String password) {
        if (password == null || !PASSWORD_POLICY.matcher(password).matches()) {
            throw new IllegalArgumentException(
                    "password_policy: минимум 8 символов, 1 цифра и 1 спецсимвол");
        }
    }
}
