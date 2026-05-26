package com.gateway.service;

import com.gateway.api.PaymentException;
import com.gateway.domain.FraudScore;
import com.gateway.domain.Transaction;
import com.gateway.domain.TxType;
import com.gateway.domain.User;
import com.gateway.ml.MlClient;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.FraudScoreRepository;
import com.gateway.repo.TransactionRepository;
import com.gateway.repo.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class TransferService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final FraudScoreRepository fraudScoreRepository;
    private final MlClient mlClient;
    private final FeatureGenerator featureGenerator;

    public TransferService(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            UserRepository userRepository,
            FraudScoreRepository fraudScoreRepository,
            MlClient mlClient,
            FeatureGenerator featureGenerator) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.fraudScoreRepository = fraudScoreRepository;
        this.mlClient = mlClient;
        this.featureGenerator = featureGenerator;
    }

    @Transactional(readOnly = true)
    public List<User> listRecipients(Long currentUserId) {
        return userRepository.findByRoleAndIdNotOrderByEmailAsc("USER", currentUserId);
    }

    @Transactional
    public Transaction transfer(
            Long senderAccountId,
            Long senderUserId,
            Long recipientUserId,
            BigDecimal amount,
            DemoProfile demoProfile) {
        if (senderUserId.equals(recipientUserId)) {
            throw PaymentException.selfTransfer();
        }

        var senderAccount = accountRepository.findById(senderAccountId).orElseThrow();
        var sender = userRepository.findById(senderUserId).orElseThrow();
        var recipient = userRepository.findById(recipientUserId).orElseThrow(() ->
                PaymentException.recipientNotFound());
        var recipientAccount = accountRepository
                .findFirstByUserIdOrderByIdAsc(recipient.getId())
                .orElseThrow(() -> PaymentException.recipientNotFound());

        if (sender.isFraudFrozen()) {
            throw PaymentException.accountFrozen();
        }
        if (amount.compareTo(senderAccount.getBalance()) > 0) {
            throw PaymentException.insufficientBalance();
        }

        List<Double> vec = featureGenerator.buildFeatures(amount, null, demoProfile);
        String featuresJson = featureGenerator.toJson(vec);
        var ml = mlClient.predict(vec);

        UUID pairId = UUID.randomUUID();

        if (Boolean.TRUE.equals(ml.fraud())) {
            var blocked = new Transaction();
            blocked.setAccountId(senderAccount.getId());
            blocked.setTxType(TxType.TRANSFER_OUT);
            blocked.setCounterpartyEmail(recipient.getEmail());
            blocked.setTransferPairId(pairId);
            blocked.setAmount(amount);
            blocked.setMerchant("P2P");
            blocked.setFeaturesJson(featuresJson);
            blocked.setMlFraudScore(ml.fraudProbability());
            blocked.setMlIsFraud(true);
            blocked.setStatus("FRAUD_BLOCKED");
            blocked.setBankStatus("NOT_ATTEMPTED");
            blocked = transactionRepository.save(blocked);
            saveFraudScore(blocked.getId(), "ML", ml.fraudProbability(), true, ml.model());
            return blocked;
        }

        senderAccount.setBalance(senderAccount.getBalance().subtract(amount));
        recipientAccount.setBalance(recipientAccount.getBalance().add(amount));
        accountRepository.save(senderAccount);
        accountRepository.save(recipientAccount);

        var outTx = new Transaction();
        outTx.setAccountId(senderAccount.getId());
        outTx.setTxType(TxType.TRANSFER_OUT);
        outTx.setCounterpartyEmail(recipient.getEmail());
        outTx.setTransferPairId(pairId);
        outTx.setAmount(amount);
        outTx.setMerchant("P2P");
        outTx.setFeaturesJson(featuresJson);
        outTx.setMlFraudScore(ml.fraudProbability());
        outTx.setMlIsFraud(false);
        outTx.setStatus("COMPLETED");
        outTx.setBankStatus("INTERNAL");
        outTx = transactionRepository.save(outTx);
        saveFraudScore(outTx.getId(), "ML", ml.fraudProbability(), false, ml.model());

        var inTx = new Transaction();
        inTx.setAccountId(recipientAccount.getId());
        inTx.setTxType(TxType.TRANSFER_IN);
        inTx.setCounterpartyEmail(sender.getEmail());
        inTx.setTransferPairId(pairId);
        inTx.setAmount(amount);
        inTx.setMerchant("P2P");
        inTx.setStatus("COMPLETED");
        inTx.setBankStatus("INTERNAL");
        transactionRepository.save(inTx);

        return outTx;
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
