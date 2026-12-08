package com.ifsc.prosigaa.config;

import com.ifsc.prosigaa.security.JwtPrincipal;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {
    private static final long REQUEST_COST = 1;
    private static final int DEFAULT_GLOBAL_LIMIT = 500;
    private static final int MAX_BUCKET_ENTRIES = 10_000;
    private static final Set<String> AUTH_ENDPOINTS = Set.of(
            "/usuario", "/usuarios",
            "/usuario/login", "/usuarios/login",
            "/usuario/cadastro", "/usuarios/cadastro"
    );

    private final int globalLimit;
    private final int authLimit;
    private final int writeLimit;
    private final int readLimit;
    private final Bucket globalBucket;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimitInterceptor(int authLimit, int writeLimit, int readLimit) {
        this(DEFAULT_GLOBAL_LIMIT, authLimit, writeLimit, readLimit);
    }

    @Autowired
    public RateLimitInterceptor(
            @Value("${app.rate-limit.global.requests-per-minute:500}") int globalLimit,
            @Value("${app.rate-limit.auth.requests-per-minute:5}") int authLimit,
            @Value("${app.rate-limit.write.requests-per-minute:30}") int writeLimit,
            @Value("${app.rate-limit.read.requests-per-minute:100}") int readLimit) {
        this.globalLimit = positiveLimit("global", globalLimit);
        this.authLimit = positiveLimit("auth", authLimit);
        this.writeLimit = positiveLimit("write", writeLimit);
        this.readLimit = positiveLimit("read", readLimit);
        this.globalBucket = createBucket(this.globalLimit);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        Profile profile = profileFor(request);
        if (profile == null) {
            return true;
        }

        // 1. Limite global protege a carga total suportada pela API antes mesmo de alocar buckets por origem.
        ConsumptionProbe globalProbe = globalBucket.tryConsumeAndReturnRemaining(REQUEST_COST);
        if (!globalProbe.isConsumed()) {
            writeRateLimitExceeded(response, globalProbe, "global");
            return false;
        }

        // 2. Limite por perfil de endpoint e origem (usuário autenticado para escrita, IP para auth/leitura).
        String identity = profile == Profile.WRITE
                ? authenticatedUserOrIp(request)
                : remoteIp(request);
        String key = profile.key + ":" + identity;
        if (buckets.size() >= MAX_BUCKET_ENTRIES && !buckets.containsKey(key)) {
            buckets.clear();
        }
        Bucket bucket = buckets.computeIfAbsent(key, ignored -> createBucket(limitFor(profile)));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(REQUEST_COST);

        if (probe.isConsumed()) {
            long remaining = Math.min(globalProbe.getRemainingTokens(), probe.getRemainingTokens());
            response.setHeader("X-Rate-Limit-Remaining", Long.toString(remaining));
            return true;
        }

        writeRateLimitExceeded(response, probe, profile.key);
        return false;
    }

    private void writeRateLimitExceeded(HttpServletResponse response, ConsumptionProbe probe, String scope)
            throws IOException {
        long retryAfterSeconds = Math.max(1,
                (probe.getNanosToWaitForRefill() + 999_999_999L) / 1_000_000_000L);
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("X-Rate-Limit-Remaining", Long.toString(probe.getRemainingTokens()));
        response.setHeader("X-Rate-Limit-Retry-After-Seconds", Long.toString(retryAfterSeconds));
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        response.setHeader("X-Rate-Limit-Scope", scope);
        response.getWriter().write("{\"erro\":\"Limite de requisições excedido\"}");
    }

    private Profile profileFor(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }

        if ("POST".equals(method) && AUTH_ENDPOINTS.contains(path)) {
            return Profile.AUTH;
        }
        if ("POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method) || "DELETE".equals(method)) {
            return Profile.WRITE;
        }
        if ("GET".equals(method)) {
            return Profile.READ;
        }
        return null;
    }

    private int limitFor(Profile profile) {
        return switch (profile) {
            case AUTH -> authLimit;
            case WRITE -> writeLimit;
            case READ -> readLimit;
        };
    }

    private Bucket createBucket(int requestsPerMinute) {
        // refillGreedy repõe tokens de forma contínua/suave ao longo do minuto, evitando picos de fronteira.
        Bandwidth limit = Bandwidth.builder()
                .capacity(requestsPerMinute)
                .refillGreedy(requestsPerMinute, Duration.ofMinutes(1))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private String authenticatedUserOrIp(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return remoteIp(request);
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof JwtPrincipal jwtPrincipal && jwtPrincipal.userId() != null) {
            return jwtPrincipal.userId().toString();
        }

        String name = authentication.getName();
        return name == null || name.isBlank() || "anonymousUser".equals(name)
                ? remoteIp(request)
                : name;
    }

    private String remoteIp(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        return ip == null || ip.isBlank() ? "unknown" : ip;
    }

    private int positiveLimit(String profile, int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Rate limit for " + profile + " must be positive.");
        }
        return limit;
    }

    public void resetarPorUsuario(Long usuarioId) {
        buckets.remove("write:" + usuarioId);
    }

    private enum Profile {
        AUTH("auth"),
        WRITE("write"),
        READ("read");

        private final String key;

        Profile(String key) {
            this.key = key;
        }
    }
}
