package com.gateway.api;

import com.gateway.api.dto.AdminDtos;
import com.gateway.api.dto.BenchmarkDtos;
import com.gateway.service.AdminUserService;
import com.gateway.service.BenchmarkService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final BenchmarkService benchmarkService;
    private final AdminUserService adminUserService;

    public AdminController(BenchmarkService benchmarkService, AdminUserService adminUserService) {
        this.benchmarkService = benchmarkService;
        this.adminUserService = adminUserService;
    }

    @PostMapping("/benchmarks/run")
    public ResponseEntity<BenchmarkDtos.BenchmarkView> run(@Valid @RequestBody BenchmarkDtos.RunRequest req) {
        long count = req.count() != null ? Math.min(req.count(), 2_000_000) : 1000;
        if (count < 1) {
            count = 1;
        }
        double fraudRatio = req.fraudRatio() != null ? Math.min(1, Math.max(0, req.fraudRatio())) : 0.1;
        var run = benchmarkService.runMlBenchmark(req.name(), count, fraudRatio);
        return ResponseEntity.ok(toView(run));
    }

    @GetMapping("/benchmarks")
    public ResponseEntity<List<BenchmarkDtos.BenchmarkView>> list() {
        return ResponseEntity.ok(benchmarkService.recent().stream().map(AdminController::toView).toList());
    }

    @GetMapping("/users")
    public ResponseEntity<List<AdminDtos.UserView>> listUsers() {
        return ResponseEntity.ok(adminUserService.listUsers());
    }

    @PostMapping("/users/{id}/unfreeze")
    public ResponseEntity<AdminDtos.UserView> unfreeze(@PathVariable Long id) {
        return ResponseEntity.ok(adminUserService.unfreeze(id));
    }

    @PostMapping("/users/{id}/balance")
    public ResponseEntity<AdminDtos.UserView> updateBalance(
            @PathVariable Long id,
            @Valid @RequestBody AdminDtos.UpdateBalanceRequest req) {
        return ResponseEntity.ok(adminUserService.updateBalance(id, req.balance()));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        adminUserService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    private static BenchmarkDtos.BenchmarkView toView(com.gateway.domain.BenchmarkRun r) {
        return new BenchmarkDtos.BenchmarkView(
                r.getId(),
                r.getName(),
                r.getTransactionCount(),
                r.getDurationMs(),
                r.getThroughputTps(),
                r.getMlAvgLatencyMs(),
                r.getMlP95LatencyMs(),
                r.getSparkNote(),
                r.getCreatedAt().toString()
        );
    }
}
