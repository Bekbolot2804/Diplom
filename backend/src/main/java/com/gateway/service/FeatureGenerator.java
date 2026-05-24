package com.gateway.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class FeatureGenerator {

    private final ObjectMapper objectMapper;

    public FeatureGenerator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** 30 признаков: V1–V28, Amount, Time — как в train.py / creditcard */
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
