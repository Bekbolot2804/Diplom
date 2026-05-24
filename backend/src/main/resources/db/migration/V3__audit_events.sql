CREATE TABLE audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_time TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_email VARCHAR(255),
    action VARCHAR(128) NOT NULL,
    method VARCHAR(8),
    uri VARCHAR(512),
    remote_ip VARCHAR(64),
    user_agent VARCHAR(512),
    status_code INTEGER,
    details TEXT
);

CREATE INDEX idx_audit_user ON audit_events (user_email);
CREATE INDEX idx_audit_time ON audit_events (event_time);
CREATE INDEX idx_audit_action ON audit_events (action);

-- Только append: запрет DELETE/UPDATE для роли приложения (для настоящего КИИ права должны настраиваться на уровне СУБД)
-- REVOKE UPDATE, DELETE ON audit_events FROM gateway; -- раскомментировать при тонкой настройке ролей
