package com.example.booking.security;

import com.example.booking.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final UserAccountService userAccountService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oauth2User = super.loadUser(userRequest);
        Map<String, Object> attrs = oauth2User.getAttributes();
        String email = stringAttr(attrs, "email");
        if (email == null || email.isBlank()) {
            throw new OAuth2AuthenticationException(new OAuth2Error("missing_email"), "Google account missing email");
        }
        String googleId = stringAttr(attrs, "sub");
        String name = stringAttr(attrs, "name");
        String picture = stringAttr(attrs, "picture");

        Long linkUserId = CustomOidcUserService.consumeLinkUserId();
        User user;
        try {
            user = (linkUserId != null)
                    ? userAccountService.linkGoogleToExistingUser(linkUserId, googleId, email, picture)
                    : userAccountService.upsertGoogleUser(googleId, email, name, picture);
        } catch (RuntimeException ex) {
            throw new OAuth2AuthenticationException(new OAuth2Error("link_failed", ex.getMessage(), null), ex.getMessage(), ex);
        }
        return new AppUserPrincipal(user, attrs, null, null);
    }

    private static String stringAttr(Map<String, Object> attrs, String key) {
        Object val = attrs.get(key);
        return val != null ? String.valueOf(val) : null;
    }
}
