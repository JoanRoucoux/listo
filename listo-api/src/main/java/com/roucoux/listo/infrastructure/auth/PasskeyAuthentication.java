package com.roucoux.listo.infrastructure.auth;

import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthentication;

public class PasskeyAuthentication extends WebAuthnAuthentication implements MemberAuthentication {

    private static final long serialVersionUID = 1L;

    private final UUID memberId;
    private final String credentialId;

    public PasskeyAuthentication(
            UUID memberId,
            PublicKeyCredentialUserEntity principal,
            Collection<? extends GrantedAuthority> authorities,
            String credentialId) {
        super(principal, authorities);
        this.memberId = memberId;
        this.credentialId = credentialId;
    }

    @Override
    public UUID memberId() {
        return memberId;
    }

    public String credentialId() {
        return credentialId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PasskeyAuthentication that
                && super.equals(other)
                && Objects.equals(memberId, that.memberId)
                && Objects.equals(credentialId, that.credentialId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), memberId, credentialId);
    }
}
