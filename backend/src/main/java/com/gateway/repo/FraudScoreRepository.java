package com.gateway.repo;

import com.gateway.domain.FraudScore;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FraudScoreRepository extends JpaRepository<FraudScore, Long> {
}
