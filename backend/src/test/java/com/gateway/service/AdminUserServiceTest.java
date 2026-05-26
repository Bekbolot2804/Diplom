package com.gateway.service;

import com.gateway.api.AdminException;
import com.gateway.domain.Account;
import com.gateway.domain.User;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock UserRepository userRepository;
    @Mock AccountRepository accountRepository;

    AdminUserService service;

    User user;
    Account account;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(userRepository, accountRepository);

        user = new User();
        setField(user, "id", 2L);
        user.setEmail("u@test.com");
        user.setRole("USER");

        account = new Account();
        setField(account, "id", 20L);
        account.setUserId(2L);
        account.setBalance(new BigDecimal("100.00"));
        account.setCurrency("USD");
    }

    @Test
    void deleteUser_deletesWhenRoleUser() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));

        service.deleteUser(2L);

        verify(userRepository).delete(user);
    }

    @Test
    void deleteUser_rejectsAdmin() {
        user.setRole("ADMIN");
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));

        AdminException ex = assertThrows(AdminException.class, () -> service.deleteUser(2L));

        assertEquals("cannot_delete_admin", ex.getCode());
        verify(userRepository, never()).delete(any());
    }

    @Test
    void updateBalance_rejectsNegative() {
        AdminException ex = assertThrows(AdminException.class, () ->
                service.updateBalance(2L, new BigDecimal("-1")));

        assertEquals("negative_balance", ex.getCode());
        verify(accountRepository, never()).save(any());
    }

    @Test
    void updateBalance_savesNewBalance() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(accountRepository.findFirstByUserIdOrderByIdAsc(2L)).thenReturn(Optional.of(account));

        service.updateBalance(2L, new BigDecimal("10000"));

        assertEquals(new BigDecimal("10000"), account.getBalance());
        verify(accountRepository).save(account);
    }

    private static void setField(Object target, String name, Object value) {
        try {
            var f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
