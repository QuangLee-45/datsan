package com.example.booking.security;

import com.example.booking.entity.User;
import com.example.booking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin-emails:}")
    private String adminEmailsCsv;

    private Set<String> adminEmails() {
        if (adminEmailsCsv == null || adminEmailsCsv.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(adminEmailsCsv.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isBlank())
                .collect(Collectors.toSet());
    }

    @Transactional
    public User upsertGoogleUser(String googleId, String email, String name, String picture) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        boolean isConfiguredAdmin = adminEmails().contains(normalizedEmail);

        User user = userRepo.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        if (user == null) {
            user = User.builder()
                    .email(normalizedEmail)
                    .name((name != null && !name.isBlank()) ? name.trim() : normalizedEmail)
                    .googleId(googleId)
                    .picture(picture)
                    .role(isConfiguredAdmin ? "ADMIN" : "USER")
                    .build();
        } else {
            user.setGoogleId(googleId);
            if (name != null && !name.isBlank()) {
                user.setName(name.trim());
            }
            if (picture != null && !picture.isBlank()) {
                user.setPicture(picture);
            }
            if (isConfiguredAdmin) {
                user.setRole("ADMIN");
            }
        }
        return userRepo.save(user);
    }

    @Transactional
    public User register(String name, String email, String rawPassword) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepo.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalStateException("Email đã được đăng ký");
        }
        String role = adminEmails().contains(normalizedEmail) ? "ADMIN" : "USER";
        User user = User.builder()
                .email(normalizedEmail)
                .name(name.trim())
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(role)
                .build();
        return userRepo.save(user);
    }
}
