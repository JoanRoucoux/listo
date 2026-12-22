package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SessionClaim;
import jakarta.servlet.http.HttpServletRequest;

final class Claims {

    private Claims() {}

    static SessionClaim of(MemberAuthentication member, HttpServletRequest request) {
        return new SessionClaim(
                member.memberId(),
                member.getName(),
                Authorities.holds(member, Authorities.ENROLLING),
                recoveryOf(member),
                member instanceof PasskeyAuthentication passkey ? passkey.credentialId() : null,
                OwnPasskey.of(member, request));
    }

    static RecoveryEntry recoveryOf(MemberAuthentication member) {
        return member instanceof EnrollingAuthentication limited ? limited.recovery() : null;
    }
}
