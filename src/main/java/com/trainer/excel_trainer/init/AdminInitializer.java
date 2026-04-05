package com.trainer.excel_trainer.init;

import com.trainer.excel_trainer.config.AppProperties;
import com.trainer.excel_trainer.entity.User;
import com.trainer.excel_trainer.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 애플리케이션 시작 시 관리자 계정을 생성한다.
 * 계정 정보는 .env → application.properties → AppProperties 경로로만 주입.
 * 이 클래스 어디에도 계정 정보를 하드코딩하지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        String username = appProperties.getAdmin().getUsername();
        String rawPassword = appProperties.getAdmin().getPassword();

        if (rawPassword == null || rawPassword.isBlank()) {
            log.warn("[AdminInitializer] ADMIN_PASSWORD not configured — skipping admin creation.");
            return;
        }

        if (userRepository.existsByUsername(username)) {
            log.info("[AdminInitializer] Admin '{}' already exists — skipped.", username);
            return;
        }

        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(rawPassword)); // BCrypt 암호화
        admin.setRoles(Set.of("ADMIN"));
        admin.setEnabled(true);

        userRepository.save(admin);
        log.info("[AdminInitializer] Admin '{}' created successfully.", username);
    }
}
