package com.example.booking.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration cfg) throws Exception {
        return cfg.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            CustomOidcUserService customOidcUserService,
            CustomOAuth2UserService customOAuth2UserService) throws Exception {

        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                // GUEST (public read-only venues, courts, clubs, explore, pass-san board, maps, masked schedule, partner sync, auth & docs)
                .requestMatchers(HttpMethod.GET, "/api/venues", "/api/venues/**", "/api/courts", "/api/courts/**", "/api/clubs", "/api/explore", "/api/explore/announcements", "/api/pass-san").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/venues/partner-sync").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/link-google/start", "/api/auth/unlink-google").authenticated()
                .requestMatchers("/api/auth/**", "/api/events/**", "/oauth2/**", "/login/**", "/health",
                        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                        "/", "/index.html", "/favicon.ico").permitAll()
                // ADMIN only
                .requestMatchers(HttpMethod.POST, "/api/venues", "/api/courts").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/venues/**", "/api/courts/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/venues/**", "/api/courts/**", "/api/explore/items/*").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/bookings").hasRole("ADMIN")
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // USER & ADMIN (authenticated)
                .requestMatchers("/api/account/**", "/api/payments/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/bookings", "/api/clubs/*/join", "/api/explore/items/*/register", "/api/explore/pass-san", "/api/pass-san", "/api/pass-san/*/claim").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/bookings/my", "/api/bookings/*", "/api/clubs/my", "/api/pass-san/my-eligible-bookings").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/bookings/*", "/api/clubs/*/leave", "/api/explore/items/*/register", "/api/pass-san/*").authenticated()
                .anyRequest().permitAll()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, authEx) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Vui lòng đăng nhập để tiếp tục\"}");
                })
                .accessDeniedHandler((req, res, accessEx) -> {
                    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"error\":\"FORBIDDEN\",\"message\":\"Bạn không có quyền thực hiện thao tác này\"}");
                })
            )
            .oauth2Login(oauth -> oauth
                .userInfoEndpoint(userInfo -> userInfo
                    .oidcUserService(customOidcUserService)
                    .userService(customOAuth2UserService)
                )
                .defaultSuccessUrl("/?login=success", true)
                .failureUrl("/?login=error")
            )
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((req, res, auth) -> {
                    res.setStatus(HttpServletResponse.SC_OK);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"ok\":true}");
                })
            );

        return http.build();
    }
}
