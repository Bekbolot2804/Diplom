package com.gateway.service;

import com.gateway.api.PaymentException;
import com.gateway.domain.Account;
import com.gateway.domain.User;
import com.gateway.ml.MlClient;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.FraudScoreRepository;
import com.gateway.repo.TransactionRepository;
import com.gateway.repo.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock TransactionRepository transactionRepository;
    @Mock AccountRepository accountRepository;
    @Mock UserRepository userRepository;
    @Mock FraudScoreRepository fraudScoreRepository;
    @Mock BankEmulator bankEmulator;
    @Mock MlClient mlClient;

    FeatureGenerator featureGenerator;
    TransactionService service;

    Account account;
    User user;

    @BeforeEach
    void setUp() {
        featureGenerator = new FeatureGenerator(new ObjectMapper());
        service = new TransactionService(
                transactionRepository,
                accountRepository,
                userRepository,
                fraudScoreRepository,
                bankEmulator,
                mlClient,
                featureGenerator);

        account = new Account();
        account.setUserId(1L);
        setField(account, "id", 10L);
        account.setBalance(new BigDecimal("100.00"));

        user = new User();
        setField(user, "id", 1L);
        user.setEmail("u@test.com");
        user.setRole("USER");
    }

    @Test
    void rejectsWhenInsufficientBalance() {
        when(accountRepository.findById(10L)).thenReturn(Optional.of(account));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(PaymentException.class, () ->
                service.createPayment(10L, new BigDecimal("150.00"), "m", null, DemoProfile.LEGIT));

        verify(mlClient, never()).predict(any());
    }

    @Test
    void rejectsWhenFraudFrozen() {
        user.setFraudFrozen(true);
        when(accountRepository.findById(10L)).thenReturn(Optional.of(account));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        PaymentException ex = assertThrows(PaymentException.class, () ->
                service.createPayment(10L, new BigDecimal("10.00"), "m", null, DemoProfile.LEGIT));

        assertEquals("account_frozen", ex.getCode());
        verify(mlClient, never()).predict(any());
    }

    @Test
    void injectsPaymentAmountIntoFeatureVector() {
        when(accountRepository.findById(10L)).thenReturn(Optional.of(account));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(mlClient.predict(any())).thenReturn(new MlClient.PredictResult(0.1, false, "test"));
        when(bankEmulator.processPayment()).thenReturn(new BankEmulator.Result("SETTLED", true));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.createPayment(10L, new BigDecimal("77.25"), "m", null, DemoProfile.LEGIT);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Double>> cap = ArgumentCaptor.forClass(List.class);
        verify(mlClient).predict(cap.capture());
        assertEquals(77.25, cap.getValue().get(28), 0.001);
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
