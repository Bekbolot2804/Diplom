package com.gateway.service;

import com.gateway.api.AdminException;
import com.gateway.api.dto.AdminDtos;
import com.gateway.domain.User;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;

    public AdminUserService(UserRepository userRepository, AccountRepository accountRepository) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.UserView> listUsers() {
        return userRepository.findAll().stream()
                .sorted(Comparator.comparing(User::getEmail))
                .map(this::toView)
                .toList();
    }

    @Transactional
    public AdminDtos.UserView unfreeze(Long userId) {
        var user = userRepository.findById(userId).orElseThrow(() -> AdminException.userNotFound());
        user.unfreezeFraud();
        userRepository.save(user);
        return toView(user);
    }

    @Transactional
    public AdminDtos.UserView updateBalance(Long userId, BigDecimal balance) {
        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw AdminException.negativeBalance();
        }
        var user = userRepository.findById(userId).orElseThrow(() -> AdminException.userNotFound());
        var account = accountRepository
                .findFirstByUserIdOrderByIdAsc(user.getId())
                .orElseThrow(AdminException::accountNotFound);
        account.setBalance(balance);
        accountRepository.save(account);
        return toView(user);
    }

    @Transactional
    public void deleteUser(Long userId) {
        var user = userRepository.findById(userId).orElseThrow(() -> AdminException.userNotFound());
        if ("ADMIN".equalsIgnoreCase(user.getRole())) {
            throw AdminException.cannotDeleteAdmin();
        }
        userRepository.delete(user);
    }

    private AdminDtos.UserView toView(User user) {
        var acc = accountRepository.findFirstByUserIdOrderByIdAsc(user.getId()).orElse(null);
        BigDecimal balance = acc != null ? acc.getBalance() : BigDecimal.ZERO;
        String currency = acc != null ? acc.getCurrency() : "USD";
        return new AdminDtos.UserView(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                balance,
                currency,
                user.isFraudFrozen(),
                user.getFraudFrozenAt(),
                user.getFraudFrozenReason(),
                user.getFraudFrozenTxId());
    }
}
