package com.gateway.service;

import com.gateway.api.PaymentException;
import com.gateway.domain.FraudScore;
import com.gateway.domain.Transaction;
import com.gateway.domain.TxType;
import com.gateway.ml.MlClient;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.FraudScoreRepository;
import com.gateway.repo.TransactionRepository;
import com.gateway.repo.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final FraudScoreRepository fraudScoreRepository;
    private final BankEmulator bankEmulator;
    private final MlClient mlClient;
    private final FeatureGenerator featureGenerator;

    public TransactionService(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            UserRepository userRepository,
            FraudScoreRepository fraudScoreRepository,
            BankEmulator bankEmulator,
            MlClient mlClient,
            FeatureGenerator featureGenerator) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.fraudScoreRepository = fraudScoreRepository;
        this.bankEmulator = bankEmulator;
        this.mlClient = mlClient;
        this.featureGenerator = featureGenerator;
    }

    @Transactional(readOnly = true)
    public List<Transaction> listForAccount(Long accountId) {
        return transactionRepository.findByAccountIdOrderByCreatedAtDesc(accountId);
    }

    @Transactional
    public Transaction createPayment(
            Long accountId,
            BigDecimal amount,
            String merchant,
            List<Double> features,
            DemoProfile demoProfile) {
        var account = accountRepository.findById(accountId).orElseThrow();
        var user = userRepository.findById(account.getUserId()).orElseThrow();

        if (user.isFraudFrozen()) {
            throw PaymentException.accountFrozen();
        }
        if (amount.compareTo(account.getBalance()) > 0) {
            throw PaymentException.insufficientBalance();
        }

        List<Double> vec = featureGenerator.buildFeatures(amount, features, demoProfile);
        String featuresJson = featureGenerator.toJson(vec);

        var ml = mlClient.predict(vec);

        var tx = new Transaction();
        tx.setAccountId(account.getId());
        tx.setTxType(TxType.PAYMENT);
        tx.setAmount(amount);
        tx.setMerchant(merchant != null ? merchant : "unknown");
        tx.setFeaturesJson(featuresJson);
        tx.setMlFraudScore(ml.fraudProbability());
        tx.setMlIsFraud(ml.fraud());

        if (Boolean.TRUE.equals(tx.getMlIsFraud())) {
            tx.setStatus("FRAUD_BLOCKED");
            tx.setBankStatus("NOT_ATTEMPTED");
            tx = transactionRepository.save(tx);
            saveFraudScore(tx.getId(), "ML", ml.fraudProbability(), true, ml.model());
            return tx;
        }

        tx.setStatus("PENDING");
        var bank = bankEmulator.processPayment();
        tx.setBankStatus(bank.status());
        if (bank.success()) {
            tx.setStatus("COMPLETED");
            account.setBalance(account.getBalance().subtract(amount));
            accountRepository.save(account);
        } else {
            tx.setStatus("FAILED");
        }
        tx = transactionRepository.save(tx);
        saveFraudScore(tx.getId(), "ML", ml.fraudProbability(), false, ml.model());
        return tx;
    }

    private void saveFraudScore(Long txId, String source, Double score, boolean fraud, String details) {
        var fs = new FraudScore();
        fs.setTransactionId(txId);
        fs.setSource(source);
        fs.setScore(score);
        fs.setFraud(fraud);
        fs.setDetailsJson(details);
        fraudScoreRepository.save(fs);
    }
}
