package com.example.booking.controller;

import com.example.booking.dto.AuthRequests.UpdateRoleRequest;
import com.example.booking.dto.UserDto;
import com.example.booking.entity.User;
import com.example.booking.repository.UserRepository;
import com.example.booking.security.AppUserPrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@Tag(name = "Admin Users")
public class AdminUserController {

    private final UserRepository userRepo;

    @GetMapping
    public List<UserDto> listUsers() {
        return userRepo.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .map(UserDto::from)
                .toList();
    }

    @PatchMapping("/{id}/role")
    public UserDto updateRole(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRoleRequest req,
            @AuthenticationPrincipal AppUserPrincipal currentAdmin) {
        String normalizedRole = req.role().trim().toUpperCase(Locale.ROOT);
        if (!"ADMIN".equals(normalizedRole) && !"USER".equals(normalizedRole)) {
            throw new IllegalArgumentException("Vai trò phải là ADMIN hoặc USER");
        }
        User target = userRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        if (currentAdmin != null && target.getId().equals(currentAdmin.getUserId()) && !"ADMIN".equals(normalizedRole)) {
            throw new IllegalArgumentException("Không thể tự hạ quyền ADMIN của chính mình");
        }
        target.setRole(normalizedRole);
        return UserDto.from(userRepo.save(target));
    }
}
