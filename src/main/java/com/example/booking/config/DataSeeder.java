package com.example.booking.config;

import com.example.booking.entity.User;
import com.example.booking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        seedIfAbsent("admin@datsan.vn", "Quản trị viên Sân Cầu Lông", "Admin@123", "ADMIN");
        seedIfAbsent("demo.user@gmail.com", "Người chơi Demo", "User@123", "USER");
    }

    private void seedIfAbsent(String email, String name, String rawPassword, String role) {
        if (!userRepo.existsByEmailIgnoreCase(email)) {
            userRepo.save(User.builder()
                    .email(email)
                    .name(name)
                    .passwordHash(passwordEncoder.encode(rawPassword))
                    .role(role)
                    .build());
        }
    }
}
