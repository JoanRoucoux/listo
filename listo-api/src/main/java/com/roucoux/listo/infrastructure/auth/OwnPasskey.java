package com.roucoux.listo.infrastructure.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;

final class OwnPasskey {

    private OwnPasskey() {}

    static String of(Authentication authentication, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null
                && session.getAttribute(SessionAttributes.REGISTERED_PASSKEY) instanceof String registered) {
            return registered;
        }
        return authentication instanceof PasskeyAuthentication passkey ? passkey.credentialId() : null;
    }
}
