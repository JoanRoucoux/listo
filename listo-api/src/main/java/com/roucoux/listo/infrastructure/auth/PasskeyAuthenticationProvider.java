package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import java.util.UUID;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthentication;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthenticationProvider;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthenticationRequestToken;

class PasskeyAuthenticationProvider implements AuthenticationProvider {

    private final WebAuthnAuthenticationProvider delegate;

    private final FindMemberUseCase members;

    PasskeyAuthenticationProvider(WebAuthnAuthenticationProvider delegate, FindMemberUseCase members) {
        this.delegate = delegate;
        this.members = members;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        WebAuthnAuthentication verified = (WebAuthnAuthentication) delegate.authenticate(authentication);
        String credentialId = ((WebAuthnAuthenticationRequestToken) authentication)
                .getWebAuthnRequest()
                .getPublicKey()
                .getRawId()
                .toBase64UrlString();
        UUID memberId = members.findByUsername(verified.getName()).orElseThrow().id();
        return new PasskeyAuthentication(memberId, verified.getPrincipal(), verified.getAuthorities(), credentialId);
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return delegate.supports(authentication);
    }
}
