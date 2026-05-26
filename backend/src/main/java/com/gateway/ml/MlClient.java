package com.gateway.ml;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.gateway.config.AppProperties;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class MlClient {

    private final WebClient webClient;
    private final Timer predictTimer;
    private final MeterRegistry meterRegistry;

    public MlClient(WebClient.Builder builder, AppProperties props, MeterRegistry registry) {
        this.meterRegistry = registry;
        this.webClient = builder.baseUrl(props.mlServiceUrl()).build();
        this.predictTimer = Timer.builder("antifraud.ml.predict")
                .description("ML antifraud prediction latency")
                .register(registry);
    }

    public PredictResult predict(List<Double> features) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            MlResponse r = webClient
                    .post()
                    .uri("/predict")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("features", features))
                    .retrieve()
                    .bodyToMono(MlResponse.class)
                    .timeout(Duration.ofSeconds(30))
                    .onErrorResume(WebClientResponseException.class, e -> Mono.empty())
                    .block(Duration.ofSeconds(35));
            sample.stop(predictTimer);
            if (r == null) {
                return new PredictResult(0.0, false, "ml_error");
            }
            return new PredictResult(r.fraudProbability(), r.isFraud(), r.model());
        } catch (Exception e) {
            sample.stop(predictTimer);
            return new PredictResult(0.0, false, "ml_error");
        }
    }

    public record PredictResult(double fraudProbability, boolean fraud, String model) {}

    /** FastAPI/Pydantic отдаёт snake_case; без @JsonProperty Jackson оставляет 0.0/false. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MlResponse(
            @JsonProperty("fraud_probability") double fraudProbability,
            @JsonProperty("is_fraud") boolean isFraud,
            String model) {}
}
