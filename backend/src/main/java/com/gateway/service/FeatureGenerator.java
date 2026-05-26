package com.gateway.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class FeatureGenerator {

    private static final double[] FRAUD_DEMO_V1_V28 = {
            3.2, 2.8, -1.5, 4.1, 2.9, -0.8, 3.5, 1.2, 2.7, 3.0,
            2.1, -2.3, 3.8, 1.7, 2.5, -1.9, 3.3, 2.0, 1.5, -0.5,
            2.8, 3.1, -1.2, 2.4, 1.8, -0.7, 3.6, 2.2
    };

    private final ObjectMapper objectMapper;

    public FeatureGenerator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 30 признаков: V1–V28, Amount (индекс 28), Time (29) — как в train.py / creditcard.
     */
    public List<Double> buildFeatures(BigDecimal amount, List<Double> clientFeatures, DemoProfile demo) {
        List<Double> f;
        if (clientFeatures != null && clientFeatures.size() == 30) {
            f = new ArrayList<>(clientFeatures);
        } else if (demo == DemoProfile.FRAUD) {
            f = fraudDemoVector();
        } else {
            f = randomLegitLike();
        }
        f.set(28, amount.doubleValue());
        return f;
    }

    public List<Double> randomLegitLike() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Double> f = new ArrayList<>(30);
        for (int i = 0; i < 28; i++) {
            f.add(r.nextGaussian());
        }
        f.add(r.nextDouble(5, 500));
        f.add(r.nextDouble(0, 172800));
        return f;
    }

    /** Шаблон из TESTING_GUIDE §4 (Amount/Time перезаписываются в buildFeatures). */
    public List<Double> fraudDemoVector() {
        List<Double> f = new ArrayList<>(30);
        for (double v : FRAUD_DEMO_V1_V28) {
            f.add(v);
        }
        f.add(15000.0);
        f.add(50000.0);
        return f;
    }

    public List<Double> randomFraudLike() {
        List<Double> f = randomLegitLike();
        for (int i = 0; i < 10; i++) {
            int idx = ThreadLocalRandom.current().nextInt(28);
            f.set(idx, f.get(idx) + ThreadLocalRandom.current().nextDouble(2, 6));
        }
        f.set(28, ThreadLocalRandom.current().nextDouble(800, 5000));
        return f;
    }

    public String toJson(List<Double> features) {
        try {
            return objectMapper.writeValueAsString(features);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
