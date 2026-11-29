package com.example.booking.controller;

import com.example.booking.dto.AuthRequests.LoginRequest;
import com.example.booking.dto.AuthRequests.RegisterRequest;
import com.example.booking.dto.UserDto;
import com.example.booking.entity.User;
import com.example.booking.repository.UserRepository;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.security.CustomOidcUserService;
import com.example.booking.security.UserAccountService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserAccountService userAccountService;
    private final UserRepository userRepo;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    @Value("${spring.security.oauth2.client.registration.google.client-id:}")
    private String googleClientId;

    @Value("${spring.security.oauth2.client.registration.google.client-secret:}")
    private String googleClientSecret;

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal AppUserPrincipal principal) {
        UserDto userDto = null;
        if (principal != null) {
            userDto = userRepo.findById(principal.getUserId())
                    .map(UserDto::from)
                    .orElseGet(() -> UserDto.from(principal));
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("authenticated", userDto != null);
        res.put("googleOAuthConfigured", isGoogleConfigured());
        res.put("googleLoginUrl", "/oauth2/authorization/google");
        res.put("user", userDto);
        return res;
    }

    @PostMapping("/login")
    public UserDto login(
            @Valid @RequestBody LoginRequest req,
            HttpServletRequest request,
            HttpServletResponse response) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email().trim().toLowerCase(), req.password()));
        saveSession(auth, request, response);
        return UserDto.from((AppUserPrincipal) auth.getPrincipal());
    }

    @PostMapping("/register")
    public ResponseEntity<UserDto> register(
            @Valid @RequestBody RegisterRequest req,
            HttpServletRequest request,
            HttpServletResponse response) {
        User created = userAccountService.register(req.name(), req.email(), req.password());
        AppUserPrincipal principal = new AppUserPrincipal(created);
        Authentication auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        saveSession(auth, request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(UserDto.from(created));
    }

    @PostMapping("/link-google/start")
    public Map<String, Object> startLinkGoogle(
            @AuthenticationPrincipal AppUserPrincipal principal,
            HttpServletRequest request) {
        request.getSession(true).setAttribute(CustomOidcUserService.LINK_SESSION_KEY, principal.getUserId());
        return Map.of(
                "ok", true,
                "googleOAuthConfigured", isGoogleConfigured(),
                "redirectUrl", "/oauth2/authorization/google"
        );
    }

    @PostMapping("/unlink-google")
    public UserDto unlinkGoogle(
            @AuthenticationPrincipal AppUserPrincipal principal,
            HttpServletRequest request,
            HttpServletResponse response) {
        User updated = userAccountService.unlinkGoogle(principal.getUserId());
        AppUserPrincipal refreshed = new AppUserPrincipal(updated);
        Authentication auth = new UsernamePasswordAuthenticationToken(
                refreshed, null, refreshed.getAuthorities());
        saveSession(auth, request, response);
        return UserDto.from(updated);
    }

    private void saveSession(Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    private boolean isGoogleConfigured() {
        return googleClientId != null && !googleClientId.isBlank() && !"not-configured".equals(googleClientId)
                && googleClientSecret != null && !googleClientSecret.isBlank() && !"not-configured".equals(googleClientSecret);
    }
}
