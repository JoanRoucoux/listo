package com.roucoux.listo.infrastructure.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.webauthn.registration.PublicKeyCredentialCreationOptionsRepository;

class SignedInSessions implements SessionAuthenticationStrategy {

    private final PublicKeyCredentialCreationOptionsRepository creationOptions;
    private final Duration lifetime;
    private final Duration pendingLifetime;

    SignedInSessions(
            PublicKeyCredentialCreationOptionsRepository creationOptions, Duration lifetime, Duration pendingLifetime) {
        this.creationOptions = creationOptions;
        this.lifetime = lifetime;
        this.pendingLifetime = pendingLifetime;
    }

    @Override
    public void onAuthentication(
            Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession();
        session.removeAttribute(SessionAttributes.REGISTERED_PASSKEY);
        creationOptions.save(request, response, null);
        Duration interval = Authorities.holds(authentication, Authorities.MEMBER) ? lifetime : pendingLifetime;
        session.setMaxInactiveInterval(Math.toIntExact(interval.toSeconds()));
    }
}
