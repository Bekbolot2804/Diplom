package com.gateway.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public class BenchmarkDtos {

    public record RunRequest(
            @Min(1) @Max(2_000_000) Long count,
            @DecimalMin("0.0") @DecimalMax("1.0") Double fraudRatio,
            @Size(max = 255) String name
    ) {}

    public record BenchmarkView(
            Long id,
            String name,
            long transactionCount,
            Long durationMs,
            Double throughputTps,
            Double mlAvgLatencyMs,
            Double mlP95LatencyMs,
            String sparkNote,
            String createdAt
    ) {}
}
