package com.gateway.repo;

import com.gateway.domain.AuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    List<AuditEvent> findTop100ByOrderByEventTimeDesc();
    List<AuditEvent> findByUserEmailOrderByEventTimeDesc(String email);
}
