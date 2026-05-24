package com.gateway.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_time", nullable = false)
    private Instant eventTime = Instant.now();

    @Column(name = "user_email", length = 255)
    private String userEmail;

    @Column(nullable = false, length = 128)
    private String action;

    @Column(length = 8)
    private String method;

    @Column(length = 512)
    private String uri;

    @Column(name = "remote_ip", length = 64)
    private String remoteIp;

    @Column(name = "user_agent", length = 512)
    private String userAgent;

    @Column(name = "status_code")
    private Integer statusCode;

    @Column(columnDefinition = "TEXT")
    private String details;

    public static AuditEvent of(String action, String userEmail, String method,
                                 String uri, String remoteIp, String userAgent,
                                 Integer statusCode, String details) {
        AuditEvent e = new AuditEvent();
        e.action = action;
        e.userEmail = userEmail;
        e.method = method;
        e.uri = uri;
        e.remoteIp = remoteIp;
        e.userAgent = userAgent;
        e.statusCode = statusCode;
        e.details = details;
        return e;
    }

    public Long getId() { return id; }
    public Instant getEventTime() { return eventTime; }
    public String getUserEmail() { return userEmail; }
    public String getAction() { return action; }
    public String getMethod() { return method; }
    public String getUri() { return uri; }
    public String getRemoteIp() { return remoteIp; }
    public String getUserAgent() { return userAgent; }
    public Integer getStatusCode() { return statusCode; }
    public String getDetails() { return details; }
}
