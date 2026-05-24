package com.gateway.repo;

import com.gateway.domain.BenchmarkRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BenchmarkRunRepository extends JpaRepository<BenchmarkRun, Long> {
    List<BenchmarkRun> findTop20ByOrderByCreatedAtDesc();
}
