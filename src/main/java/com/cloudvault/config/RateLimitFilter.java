package com.cloudvault.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

public class RateLimitFilter extends OncePerRequestFilter {

    private static final int REGISTRATION_LIMIT = 5;
    private static final int LOGIN_LIMIT = 10;
    private static final int API_LIMIT = 120;

    private final boolean enabled;

    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterAccess(Duration.ofMinutes(15))
            .build();

    public RateLimitFilter(boolean enabled) {
        this.enabled = enabled;
    }

    private Bucket createBucket(int capacity) {

        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillGreedy(capacity, Duration.ofMinutes(1))
                .build();

        return Bucket.builder()
                .addLimit(limit)
                .build();
    }

    private Bucket resolveBucket(String key, int capacity) {
        return buckets.get(key, ignored -> createBucket(capacity));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String requestPath = request.getRequestURI()
                .substring(request.getContextPath().length());

        if (!requestPath.startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = request.getRemoteAddr();

        int limit;
        String bucketKey;

        if (requestPath.equals("/api/auth/register")) {

            limit = REGISTRATION_LIMIT;
            bucketKey = "REGISTER:" + clientIp;

        } else if (requestPath.equals("/api/auth/login")) {

            limit = LOGIN_LIMIT;
            bucketKey = "LOGIN:" + clientIp;

        } else {

            limit = API_LIMIT;
            bucketKey = "API:" + clientIp;
        }

        Bucket bucket = resolveBucket(bucketKey, limit);

        ConsumptionProbe probe =
                bucket.tryConsumeAndReturnRemaining(1);

        response.setHeader(
                "X-RateLimit-Limit",
                String.valueOf(limit)
        );

        if (probe.isConsumed()) {

            response.setHeader(
                    "X-RateLimit-Remaining",
                    String.valueOf(probe.getRemainingTokens())
            );

            filterChain.doFilter(request, response);
            return;
        }

        long retryAfterSeconds = Math.max(
                1,
                TimeUnit.NANOSECONDS.toSeconds(
                        probe.getNanosToWaitForRefill()
                ) + 1
        );

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());

        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        response.setHeader(
                "Retry-After",
                String.valueOf(retryAfterSeconds)
        );

        response.setHeader("X-RateLimit-Remaining", "0");

        response.getWriter().write(
                "{\"timestamp\":\"" + Instant.now()
                        + "\",\"status\":429,"
                        + "\"error\":\"Too Many Requests\","
                        + "\"message\":\"API rate limit exceeded. Please try again later.\"}"
        );
    }
}