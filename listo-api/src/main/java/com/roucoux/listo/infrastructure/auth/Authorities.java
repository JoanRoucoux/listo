package com.roucoux.listo.infrastructure.auth;

import org.springframework.security.core.Authentication;

public final class Authorities {

    public static final String ENROLLING = "ENROLLING";

    public static final String MEMBER = "MEMBER";

    private Authorities() {}

    public static boolean holds(Authentication authentication, String authority) {
        return authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(granted -> authority.equals(granted.getAuthority()));
    }
}
