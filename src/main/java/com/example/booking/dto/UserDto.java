package com.example.booking.dto;

import com.example.booking.entity.User;
import com.example.booking.security.AppUserPrincipal;

public record UserDto(
        Long id,
        String email,
        String name,
        String picture,
        String role
) {
    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getEmail(), u.getName(), u.getPicture(), u.getRole());
    }

    public static UserDto from(AppUserPrincipal p) {
        return new UserDto(p.getUserId(), p.getEmail(), p.getDisplayName(), p.getPicture(), p.getRole());
    }
}
