package com.gateway.api;

import com.gateway.api.dto.TransactionDtos;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.UserRepository;
import com.gateway.service.DemoProfile;
import com.gateway.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;

    public TransactionController(
            TransactionService transactionService,
            UserRepository userRepository,
            AccountRepository accountRepository) {
        this.transactionService = transactionService;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
    }

    @GetMapping
    public ResponseEntity<List<TransactionDtos.TransactionView>> list(@AuthenticationPrincipal String email) {
        var user = userRepository.findByEmail(email).orElseThrow();
        var acc = accountRepository.findFirstByUserIdOrderByIdAsc(user.getId()).orElseThrow();
        var list = transactionService.listForAccount(acc.getId()).stream()
                .map(TransactionMapper::toView)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PostMapping
    public ResponseEntity<TransactionDtos.TransactionView> create(
            @AuthenticationPrincipal String email,
            @Valid @RequestBody TransactionDtos.CreateRequest req) {
        var user = userRepository.findByEmail(email).orElseThrow();
        var acc = accountRepository.findFirstByUserIdOrderByIdAsc(user.getId()).orElseThrow();
        var t = transactionService.createPayment(
                acc.getId(),
                req.amount(),
                req.merchant(),
                req.features(),
                DemoProfile.fromRequest(req.demoProfile()));
        return ResponseEntity.ok(TransactionMapper.toView(t));
    }
}
