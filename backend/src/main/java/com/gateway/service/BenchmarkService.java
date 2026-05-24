package com.gateway.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gateway.domain.BenchmarkRun;
import com.gateway.ml.MlClient;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.BenchmarkRunRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class BenchmarkService {

    private final MlClient mlClient;
    private final FeatureGenerator featureGenerator;
    private final BenchmarkRunRepository benchmarkRunRepository;
    private final AccountRepository accountRepository;
    private final ObjectMapper objectMapper;

    public BenchmarkService(
            MlClient mlClient,
            FeatureGenerator featureGenerator,
            BenchmarkRunRepository benchmarkRunRepository,
            AccountRepository accountRepository,
            ObjectMapper objectMapper) {
        this.mlClient = mlClient;
        this.featureGenerator = featureGenerator;
        this.benchmarkRunRepository = benchmarkRunRepository;
        this.accountRepository = accountRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public BenchmarkRun runMlBenchmark(String name, long count, double fraudRatio) {
        long start = System.currentTimeMillis();
        List<Long> latencies = new ArrayList<>();
        long fraudCalls = Math.round(count * fraudRatio);
        for (long i = 0; i < count; i++) {
            List<Double> f = i < fraudCalls ? featureGenerator.randomFraudLike() : featureGenerator.randomLegitLike();
            long t0 = System.nanoTime();
            mlClient.predict(f);
            latencies.add((System.nanoTime() - t0) / 1_000_000L);
        }
        long duration = System.currentTimeMillis() - start;
        latencies.sort(Long::compareTo);
        double avg = latencies.stream().mapToLong(Long::longValue).average().orElse(0);
        int p95idx = (int) Math.floor(latencies.size() * 0.95);
        double p95 = latencies.isEmpty() ? 0 : latencies.get(Math.min(p95idx, latencies.size() - 1));

        var run = new BenchmarkRun();
        run.setName(name != null ? name : "ml-benchmark");
        run.setTransactionCount(count);
        run.setDurationMs(duration);
        run.setThroughputTps(count / (duration / 1000.0));
        run.setMlAvgLatencyMs(avg);
        run.setMlP95LatencyMs(p95);
        run.setSparkNote("Spark обрабатывает транзакции асинхронно из PostgreSQL; см. antifraud-spark-job.");
        try {
            Map<String, Object> extra = new HashMap<>();
            extra.put("fraudRatio", fraudRatio);
            extra.put("accountSampleId", accountRepository.findAll().stream().findFirst().map(a -> a.getId()).orElse(null));
            run.setExtraJson(objectMapper.writeValueAsString(extra));
        } catch (JsonProcessingException e) {
            run.setExtraJson("{}");
        }
        return benchmarkRunRepository.save(run);
    }

    @Transactional(readOnly = true)
    public List<BenchmarkRun> recent() {
        return benchmarkRunRepository.findTop20ByOrderByCreatedAtDesc();
    }
}
