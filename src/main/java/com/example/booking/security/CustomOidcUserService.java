package com.example.booking.security;

import com.example.booking.entity.User;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@RequiredArgsConstructor
public class CustomOidcUserService extends OidcUserService {

    public static final String LINK_SESSION_KEY = "LINK_GOOGLE_USER_ID";

    private final UserAccountService userAccountService;

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);
        String email = oidcUser.getEmail();
        if (email == null || email.isBlank()) {
            throw new OAuth2AuthenticationException(new OAuth2Error("missing_email"), "Google account missing email");
        }
        String googleId = oidcUser.getSubject();
        String name = oidcUser.getFullName();
        String picture = oidcUser.getPicture();

        Long linkUserId = consumeLinkUserId();
        User user;
        try {
            user = (linkUserId != null)
                    ? userAccountService.linkGoogleToExistingUser(linkUserId, googleId, email, picture)
                    : userAccountService.upsertGoogleUser(googleId, email, name, picture);
        } catch (RuntimeException ex) {
            throw new OAuth2AuthenticationException(new OAuth2Error("link_failed", ex.getMessage(), null), ex.getMessage(), ex);
        }
        return new AppUserPrincipal(user, oidcUser.getAttributes(), oidcUser.getIdToken(), oidcUser.getUserInfo());
    }

    static Long consumeLinkUserId() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return null;
        }
        HttpSession session = attrs.getRequest().getSession(false);
        if (session == null) {
            return null;
        }
        Object val = session.getAttribute(LINK_SESSION_KEY);
        session.removeAttribute(LINK_SESSION_KEY);
        return (val instanceof Long id) ? id : null;
    }
}
