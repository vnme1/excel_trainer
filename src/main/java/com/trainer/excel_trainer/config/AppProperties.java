package com.trainer.excel_trainer.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * application.properties의 app.* 값을 타입-세이프하게 바인딩.
 * 하드코딩 없이 환경변수(.env) → application.properties → 이 클래스로 주입.
 */
@Component
@ConfigurationProperties(prefix = "app")
@Getter
@Setter
public class AppProperties {

    private String allowedOrigins;
    private Jwt jwt = new Jwt();
    private RateLimit rateLimit = new RateLimit();
    private Admin admin = new Admin();

    @Getter
    @Setter
    public static class Jwt {
        private String secret;
        private long expirationMs;
    }

    @Getter
    @Setter
    public static class RateLimit {
        private long capacity;
        private long refillTokens;
        private long refillSeconds;
    }

    /** 관리자 계정 — .env의 ADMIN_* 환경변수로만 설정 */
    @Getter
    @Setter
    public static class Admin {
        private String username = "admin";
        private String password; // 반드시 .env에서 설정 (기본값 없음)
    }

    /** Claude API — .env의 ANTHROPIC_* 환경변수로만 설정 */
    private Anthropic anthropic = new Anthropic();

    @Getter
    @Setter
    public static class Anthropic {
        private String apiKey;
        private String model = "claude-haiku-4-5-20251001";

        public boolean isConfigured() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
}
