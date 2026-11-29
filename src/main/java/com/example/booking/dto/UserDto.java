package com.example.booking.dto;

import com.example.booking.entity.User;
import com.example.booking.security.AppUserPrincipal;

public record UserDto(
        Long id,
        String email,
        String name,
        String picture,
        String role,
        boolean googleLinked,
        String googleEmail
) {
    public static UserDto from(User u) {
        boolean linked = u.getGoogleId() != null && !u.getGoogleId().isBlank();
        return new UserDto(u.getId(), u.getEmail(), u.getName(), u.getPicture(), u.getRole(), linked, u.getGoogleEmail());
    }

    public static UserDto from(AppUserPrincipal p) {
        boolean linked = p.getGoogleId() != null && !p.getGoogleId().isBlank();
        return new UserDto(p.getUserId(), p.getEmail(), p.getDisplayName(), p.getPicture(), p.getRole(), linked, p.getGoogleEmail());
    }
}
