package com.trainer.excel_trainer.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity   // @PreAuthorize 활성화
@RequiredArgsConstructor
public class SecurityConfig {

    /**
     * AppProperties를 통해 .env → application.properties 값을 주입받는다.
     * 코드 어디에도 시크릿을 하드코딩하지 않는다.
     */
    private final AppProperties appProperties;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // 관리자 API — ROLE_ADMIN 전용 (반드시 공개 규칙보다 앞에 선언)
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // 공개 API
                .requestMatchers(
                    "/api/formula/**",
                    "/api/problems/**",
                    "/api/analytics/**"
                ).permitAll()
                // H2 콘솔 (dev 전용 — prod 프로파일에서는 콘솔 비활성화됨)
                .requestMatchers("/h2-console/**").permitAll()
                // 그 외 모든 요청은 인증 필요
                .anyRequest().authenticated()
            )
            // HTTP Basic Auth: Authorization: Basic base64(username:password)
            // 관리자 계정 정보는 .env → application.properties → AdminInitializer 경로로만 주입
            .httpBasic(Customizer.withDefaults())
            .headers(headers -> headers
                // H2 콘솔은 iframe을 사용하므로 sameOrigin 허용
                .frameOptions(frame -> frame.sameOrigin())
                .xssProtection(xss -> xss.disable())
                .contentSecurityPolicy(csp ->
                    csp.policyDirectives(
                        "default-src 'self'; " +
                        "script-src 'self' 'unsafe-inline'; " +  // H2 콘솔 JS 허용
                        "object-src 'none'"))
            );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // .env의 ALLOWED_ORIGINS (쉼표 구분) → 허용 도메인 목록
        // 예: http://localhost:5173,http://localhost:3000
        List<String> origins = Arrays.asList(
                appProperties.getAllowedOrigins().split(",")
        );
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    /**
     * BCrypt 강도 12 사용.
     * 사용자 비밀번호는 반드시 이 빈으로 암호화 후 저장할 것.
     * 예: passwordEncoder.encode(rawPassword)
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
