package com.gateway.api;

import com.gateway.api.dto.TransferDtos;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.UserRepository;
import com.gateway.service.DemoProfile;
import com.gateway.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;

    public TransferController(
            TransferService transferService,
            UserRepository userRepository,
            AccountRepository accountRepository) {
        this.transferService = transferService;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
    }

    @GetMapping("/recipients")
    public ResponseEntity<List<TransferDtos.RecipientView>> recipients(
            @AuthenticationPrincipal String email) {
        var user = userRepository.findByEmail(email).orElseThrow();
        var list = transferService.listRecipients(user.getId()).stream()
                .map(u -> new TransferDtos.RecipientView(u.getId(), u.getEmail()))
                .toList();
        return ResponseEntity.ok(list);
    }

    @PostMapping
    public ResponseEntity<TransferDtos.TransferView> create(
            @AuthenticationPrincipal String email,
            @Valid @RequestBody TransferDtos.CreateTransferRequest req) {
        var sender = userRepository.findByEmail(email).orElseThrow();
        var senderAccount = accountRepository.findFirstByUserIdOrderByIdAsc(sender.getId()).orElseThrow();
        var tx = transferService.transfer(
                senderAccount.getId(),
                sender.getId(),
                req.recipientUserId(),
                req.amount(),
                DemoProfile.fromRequest(req.demoProfile()));
        return ResponseEntity.ok(toTransferView(tx));
    }

    private static TransferDtos.TransferView toTransferView(com.gateway.domain.Transaction t) {
        return new TransferDtos.TransferView(
                t.getId(),
                t.getAmount(),
                t.getTxType(),
                t.getCounterpartyEmail(),
                t.getMerchant(),
                t.getStatus(),
                t.getBankStatus(),
                t.getMlFraudScore(),
                t.getMlIsFraud(),
                t.getSparkFraudScore(),
                t.getSparkIsFraud(),
                t.getCreatedAt().toString()
        );
    }
}
