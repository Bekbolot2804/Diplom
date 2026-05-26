package com.gateway.service;

import com.gateway.api.PaymentException;
import com.gateway.domain.Account;
import com.gateway.domain.Transaction;
import com.gateway.domain.TxType;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock TransactionRepository transactionRepository;
    @Mock AccountRepository accountRepository;
    @Mock UserRepository userRepository;
    @Mock FraudScoreRepository fraudScoreRepository;
    @Mock MlClient mlClient;

    FeatureGenerator featureGenerator;
    TransferService service;

    Account senderAccount;
    Account recipientAccount;
    User sender;
    User recipient;

    @BeforeEach
    void setUp() {
        featureGenerator = new FeatureGenerator(new ObjectMapper());
        service = new TransferService(
                transactionRepository,
                accountRepository,
                userRepository,
                fraudScoreRepository,
                mlClient,
                featureGenerator);

        senderAccount = new Account();
        senderAccount.setUserId(1L);
        setField(senderAccount, "id", 10L);
        senderAccount.setBalance(new BigDecimal("1000.00"));

        recipientAccount = new Account();
        recipientAccount.setUserId(2L);
        setField(recipientAccount, "id", 20L);
        recipientAccount.setBalance(new BigDecimal("500.00"));

        sender = new User();
        setField(sender, "id", 1L);
        sender.setEmail("sender@test.com");
        sender.setRole("USER");

        recipient = new User();
        setField(recipient, "id", 2L);
        recipient.setEmail("recipient@test.com");
        recipient.setRole("USER");
    }

    @Test
    void rejectsSelfTransfer() {
        PaymentException ex = assertThrows(PaymentException.class, () ->
                service.transfer(10L, 1L, 1L, new BigDecimal("10.00"), DemoProfile.LEGIT));

        assertEquals("self_transfer", ex.getCode());
        verify(mlClient, never()).predict(any());
    }

    @Test
    void rejectsWhenInsufficientBalance() {
        when(accountRepository.findById(10L)).thenReturn(Optional.of(senderAccount));
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(recipient));
        when(accountRepository.findFirstByUserIdOrderByIdAsc(2L)).thenReturn(Optional.of(recipientAccount));

        assertThrows(PaymentException.class, () ->
                service.transfer(10L, 1L, 2L, new BigDecimal("2000.00"), DemoProfile.LEGIT));

        verify(mlClient, never()).predict(any());
    }

    @Test
    void successfulTransferDebitsAndCredits() {
        when(accountRepository.findById(10L)).thenReturn(Optional.of(senderAccount));
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(recipient));
        when(accountRepository.findFirstByUserIdOrderByIdAsc(2L)).thenReturn(Optional.of(recipientAccount));
        when(mlClient.predict(any())).thenReturn(new MlClient.PredictResult(0.05, false, "test"));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Transaction out = service.transfer(10L, 1L, 2L, new BigDecimal("100.00"), DemoProfile.LEGIT);

        assertEquals(TxType.TRANSFER_OUT, out.getTxType());
        assertEquals("COMPLETED", out.getStatus());
        assertEquals("INTERNAL", out.getBankStatus());
        assertEquals(new BigDecimal("900.00"), senderAccount.getBalance());
        assertEquals(new BigDecimal("600.00"), recipientAccount.getBalance());

        ArgumentCaptor<Transaction> txCap = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(2)).save(txCap.capture());
        var saved = txCap.getAllValues();
        assertTrue(saved.stream().anyMatch(t -> TxType.TRANSFER_IN.equals(t.getTxType())));
        verify(accountRepository, times(2)).save(any(Account.class));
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
