package com.gateway.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "benchmark_runs")
public class BenchmarkRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(name = "transaction_count", nullable = false)
    private long transactionCount;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "throughput_tps")
    private Double throughputTps;

    @Column(name = "ml_avg_latency_ms")
    private Double mlAvgLatencyMs;

    @Column(name = "ml_p95_latency_ms")
    private Double mlP95LatencyMs;

    @Column(name = "spark_note")
    private String sparkNote;

    @Column(name = "extra_json")
    private String extraJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public long getTransactionCount() {
        return transactionCount;
    }

    public void setTransactionCount(long transactionCount) {
        this.transactionCount = transactionCount;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }

    public Double getThroughputTps() {
        return throughputTps;
    }

    public void setThroughputTps(Double throughputTps) {
        this.throughputTps = throughputTps;
    }

    public Double getMlAvgLatencyMs() {
        return mlAvgLatencyMs;
    }

    public void setMlAvgLatencyMs(Double mlAvgLatencyMs) {
        this.mlAvgLatencyMs = mlAvgLatencyMs;
    }

    public Double getMlP95LatencyMs() {
        return mlP95LatencyMs;
    }

    public void setMlP95LatencyMs(Double mlP95LatencyMs) {
        this.mlP95LatencyMs = mlP95LatencyMs;
    }

    public String getSparkNote() {
        return sparkNote;
    }

    public void setSparkNote(String sparkNote) {
        this.sparkNote = sparkNote;
    }

    public String getExtraJson() {
        return extraJson;
    }

    public void setExtraJson(String extraJson) {
        this.extraJson = extraJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
