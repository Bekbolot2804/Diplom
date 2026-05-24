package com.gateway.service;

import com.gateway.config.AppProperties;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;

@Service
public class BankEmulator {

    private final AppProperties props;

    public BankEmulator(AppProperties props) {
        this.props = props;
    }

    public Result processPayment() {
        var b = props.bank();
        long delay = ThreadLocalRandom.current().nextLong(b.delayMsMin(), b.delayMsMax() + 1);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        boolean ok = ThreadLocalRandom.current().nextDouble() >= b.failureRate();
        return ok ? new Result("SETTLED", true) : new Result("DECLINED", false);
    }

    public record Result(String status, boolean success) {}
}
