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
import java.util.NoSuchElementException;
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

        User user = null;
        if (googleId != null && !googleId.isBlank()) {
            user = userRepo.findByGoogleId(googleId).orElse(null);
        }
        if (user == null) {
            user = userRepo.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        }

        if (user == null) {
            user = User.builder()
                    .email(normalizedEmail)
                    .name((name != null && !name.isBlank()) ? name.trim() : normalizedEmail)
                    .googleId(googleId)
                    .googleEmail(normalizedEmail)
                    .picture(picture)
                    .role(isConfiguredAdmin ? "ADMIN" : "USER")
                    .build();
        } else {
            user.setGoogleId(googleId);
            user.setGoogleEmail(normalizedEmail);
            if ((user.getName() == null || user.getName().isBlank()) && name != null && !name.isBlank()) {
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
    public User linkGoogleToExistingUser(Long userId, String googleId, String googleEmail, String picture) {
        String normalizedEmail = googleEmail.trim().toLowerCase(Locale.ROOT);
        if (googleId != null && !googleId.isBlank()) {
            User owner = userRepo.findByGoogleId(googleId).orElse(null);
            if (owner != null && !owner.getId().equals(userId)) {
                throw new IllegalStateException("Tài khoản Google này đã được liên kết với người dùng khác");
            }
        }
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        user.setGoogleId(googleId);
        user.setGoogleEmail(normalizedEmail);
        if (picture != null && !picture.isBlank()) {
            user.setPicture(picture);
        }
        return userRepo.save(user);
    }

    @Transactional
    public User unlinkGoogle(Long userId) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            throw new IllegalStateException("Tài khoản đăng nhập bằng Google chưa có mật khẩu, không thể huỷ liên kết");
        }
        user.setGoogleId(null);
        user.setGoogleEmail(null);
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

    @Transactional
    public User updateDisplayName(Long userId, String rawName) {
        String clean = rawName != null ? rawName.trim() : "";
        if (clean.length() < 2 || clean.length() > 120) {
            throw new IllegalArgumentException("Họ tên phải từ 2 đến 120 ký tự");
        }
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        user.setName(clean);
        return userRepo.save(user);
    }

    @Transactional
    public User changePassword(Long userId, String currentPassword, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("Mật khẩu mới phải có ít nhất 6 ký tự");
        }
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        if (user.getPasswordHash() != null && !user.getPasswordHash().isBlank()) {
            if (currentPassword == null || currentPassword.isBlank()
                    || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
                throw new IllegalArgumentException("Mật khẩu hiện tại không đúng");
            }
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        return userRepo.save(user);
    }
}
