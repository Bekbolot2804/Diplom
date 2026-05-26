package com.gateway.api;

import com.gateway.api.dto.AuthDtos;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.UserRepository;
import com.gateway.security.JwtBlacklistService;
import com.gateway.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final JwtBlacklistService blacklistService;

    public AuthController(AuthService authService, UserRepository userRepository,
                          AccountRepository accountRepository, JwtBlacklistService blacklistService) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.blacklistService = blacklistService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthDtos.TokenResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest req) {
        try {
            var u = authService.register(req.email(), req.password());
            String token = authService.login(req.email(), req.password());
            return ResponseEntity.ok(new AuthDtos.TokenResponse(token));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody AuthDtos.LoginRequest req) {
        try {
            String token = authService.login(req.email(), req.password());
            return ResponseEntity.ok(new AuthDtos.TokenResponse(token));
        } catch (IllegalStateException e) {
            // ИАФ.2: аккаунт заблокирован
            return ResponseEntity.status(423)
                    .body(java.util.Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(401).build();
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String bearer) {
        if (bearer != null && bearer.startsWith("Bearer ")) {
            blacklistService.blacklist(bearer.substring(7));
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDtos.MeResponse> me(@AuthenticationPrincipal String email) {
        if (email == null) {
            return ResponseEntity.status(401).build();
        }
        var user = userRepository.findByEmail(email).orElseThrow();
        var acc = accountRepository.findFirstByUserIdOrderByIdAsc(user.getId()).orElseThrow();
        return ResponseEntity.ok(new AuthDtos.MeResponse(
                user.getEmail(),
                user.getRole(),
                acc.getId(),
                acc.getBalance(),
                acc.getCurrency(),
                user.isFraudFrozen()));
    }
}
