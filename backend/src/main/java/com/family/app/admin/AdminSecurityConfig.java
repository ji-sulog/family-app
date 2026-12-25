package com.family.app.admin;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.SecurityContextRepository;

/** 관리자 주소에만 거는 규칙. 가족용 SecurityConfig보다 먼저 보고, 그쪽은 이 규칙이 있는지 모른다. */
@Configuration
class AdminSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain adminApi(HttpSecurity http, SecurityContextRepository contexts, AdminCredential credential) throws Exception {
        return http
                .securityMatcher("/api/admin/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // 끄지 않으면 거절한 GET마다 돌아갈 주소를 기억하려고 세션을 한 줄씩 저장한다
                .requestCache(AbstractHttpConfigurer::disable)
                .securityContext(c -> c.securityContextRepository(contexts))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/admin/login").permitAll()
                        // "로그인했으면 통과"가 아니라 누구로 로그인했는지 본다
                        .anyRequest().access((login, request) ->
                                new AuthorizationDecision(credential.accepts(login.get().getPrincipal()))))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }
}
