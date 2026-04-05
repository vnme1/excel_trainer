package com.trainer.excel_trainer.interceptor;

import com.trainer.excel_trainer.config.AppProperties;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * IP별 Bucket4j 토큰 버킷으로 /api/** 요청을 제한한다.
 * 한도: app.rate-limit.* (기본 분당 60회).
 *
 * Vercel / 프록시 환경에서 실제 IP는 X-Forwarded-For 헤더에 담긴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final AppProperties appProperties;

    // IP → Bucket. 실 운영 시 Caffeine/Redis 캐시로 교체 권장.
    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws IOException {

        String ip = resolveClientIp(request);
        Bucket bucket = buckets.computeIfAbsent(ip, k -> buildBucket());

        if (bucket.tryConsume(1)) {
            return true;
        }

        log.warn("[RateLimit] Too many requests from IP={}", ip);
        writeTooManyRequests(response);
        return false;
    }

    // ─── Internal ────────────────────────────────────────────────────────────

    private Bucket buildBucket() {
        AppProperties.RateLimit cfg = appProperties.getRateLimit();
        Bandwidth limit = Bandwidth.classic(
                cfg.getCapacity(),
                Refill.greedy(cfg.getRefillTokens(),
                        Duration.ofSeconds(cfg.getRefillSeconds()))
        );
        return Bucket.builder().addLimit(limit).build();
    }

    /**
     * Vercel / 리버스 프록시는 실제 IP를 X-Forwarded-For 첫 번째 값에 담는다.
     * 신뢰할 수 없는 헤더 위조를 막기 위해 첫 항목만 취한다.
     */
    private String resolveClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    private void writeTooManyRequests(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                "{\"error\":\"요청이 너무 많습니다. 잠시 후 다시 시도해주세요.\"}");
    }
}
