package com.trainer.excel_trainer.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

/**
 * 애플리케이션 사용자 엔티티.
 * 비밀번호는 반드시 BCryptPasswordEncoder로 암호화하여 저장한다.
 * 평문 비밀번호를 이 테이블에 저장하는 코드는 절대 작성하지 말 것.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    /** BCrypt 해시값만 저장 */
    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private boolean enabled = true;

    /**
     * 역할 목록: "ADMIN", "USER" 등
     * Spring Security의 hasRole("ADMIN") → ROLE_ADMIN 접두어 자동 적용
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role")
    private Set<String> roles = new HashSet<>();
}
