package com.gateway.ml;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MlClientTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void deserializesFastApiSnakeCaseResponse() throws Exception {
        String json = """
                {"fraud_probability":0.973,"is_fraud":true,"model":"logistic_regression"}
                """;
        MlClient.MlResponse r = mapper.readValue(json, MlClient.MlResponse.class);
        assertEquals(0.973, r.fraudProbability(), 1e-6);
        assertTrue(r.isFraud());
        assertEquals("logistic_regression", r.model());
    }
}
