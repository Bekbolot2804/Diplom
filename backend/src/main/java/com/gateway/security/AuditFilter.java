package com.gateway.security;

import com.gateway.domain.AuditEvent;
import com.gateway.repo.AuditEventRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;

/**
 * РСБ (ФСТЭК): регистрирует все HTTP-запросы к /api/** с кодом ответа и принципалом.
 * Записи append-only — без UPDATE/DELETE в репозитории.
 */
@Component
public class AuditFilter extends OncePerRequestFilter {

    private static final String FORWARDED_FOR = "X-Forwarded-For";

    private final AuditEventRepository auditRepo;

    public AuditFilter(AuditEventRepository auditRepo) {
        this.auditRepo = auditRepo;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        var wrapped = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(request, wrapped);
        } finally {
            wrapped.copyBodyToResponse();
            String userEmail = resolveEmail();
            String action = classifyAction(request.getMethod(), request.getRequestURI());
            String ip = resolveIp(request);
            String ua = request.getHeader("User-Agent");
            auditRepo.save(AuditEvent.of(
                    action,
                    userEmail,
                    request.getMethod(),
                    request.getRequestURI(),
                    ip,
                    ua != null ? ua.substring(0, Math.min(ua.length(), 512)) : null,
                    wrapped.getStatus(),
                    null
            ));
        }
    }

    private String resolveEmail() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return null;
    }

    private String resolveIp(HttpServletRequest req) {
        String xff = req.getHeader(FORWARDED_FOR);
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    private String classifyAction(String method, String uri) {
        if (uri.contains("/auth/login"))  return "AUTH_LOGIN";
        if (uri.contains("/auth/register")) return "AUTH_REGISTER";
        if (uri.contains("/auth/me"))     return "AUTH_ME";
        if (uri.contains("/transactions") && "POST".equals(method)) return "TX_CREATE";
        if (uri.contains("/transactions") && "GET".equals(method))  return "TX_LIST";
        if (uri.contains("/admin"))       return "ADMIN_ACTION";
        return method + " " + uri;
    }
}
