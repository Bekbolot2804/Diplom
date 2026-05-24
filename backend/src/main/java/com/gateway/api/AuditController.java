package com.gateway.api;

import com.gateway.domain.AuditEvent;
import com.gateway.repo.AuditEventRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/audit")
public class AuditController {

    private final AuditEventRepository repo;

    public AuditController(AuditEventRepository repo) {
        this.repo = repo;
    }

    /** Последние 100 событий (доступно только ADMIN, защита через SecurityConfig). */
    @GetMapping
    public ResponseEntity<List<AuditEvent>> recent() {
        return ResponseEntity.ok(repo.findTop100ByOrderByEventTimeDesc());
    }

    @GetMapping("/user/{email}")
    public ResponseEntity<List<AuditEvent>> byUser(@PathVariable String email) {
        return ResponseEntity.ok(repo.findByUserEmailOrderByEventTimeDesc(email));
    }
}
