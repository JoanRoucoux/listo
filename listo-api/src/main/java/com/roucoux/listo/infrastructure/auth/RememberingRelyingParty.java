package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.port.in.RegisterPasskeyUseCase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialCreationOptionsRequest;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialRequestOptionsRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyAuthenticationRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyRegistrationRequest;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class RememberingRelyingParty implements WebAuthnRelyingPartyOperations {

    private static final String LOCK_CREDENTIAL =
            "select credential_id from user_credentials where credential_id = ? for update";

    private final WebAuthnRelyingPartyOperations delegate;
    private final TransactionOperations transactions;
    private final RegisterPasskeyUseCase registrations;
    private final MemberSessions sessions;
    private final JdbcOperations jdbc;

    RememberingRelyingParty(
            WebAuthnRelyingPartyOperations delegate,
            TransactionOperations transactions,
            RegisterPasskeyUseCase registrations,
            MemberSessions sessions,
            JdbcOperations jdbc) {
        this.delegate = delegate;
        this.transactions = transactions;
        this.registrations = registrations;
        this.sessions = sessions;
        this.jdbc = jdbc;
    }

    @Override
    public PublicKeyCredentialCreationOptions createPublicKeyCredentialCreationOptions(
            PublicKeyCredentialCreationOptionsRequest request) {
        return transactions.execute(transaction -> {
            lockOpenSession(currentRequest());
            return delegate.createPublicKeyCredentialCreationOptions(request);
        });
    }

    @Override
    public CredentialRecord registerCredential(RelyingPartyRegistrationRequest request) {
        return transactions.execute(transaction -> {
            HttpServletRequest current = currentRequest();
            MemberAuthentication member = lockOpenSession(current);
            CredentialRecord registered = delegate.registerCredential(request);
            HttpSession session = current.getSession();
            session.setAttribute(
                    SessionAttributes.REGISTERED_PASSKEY,
                    registered.getCredentialId().toBase64UrlString());
            RecoveryEntry recovery = Claims.recoveryOf(member);
            if (recovery != null) {
                registrations.registered(member.memberId(), recovery);
                sessions.endOthers(member.getName(), session.getId());
            }
            return registered;
        });
    }

    @Override
    public PublicKeyCredentialRequestOptions createCredentialRequestOptions(
            PublicKeyCredentialRequestOptionsRequest request) {
        return delegate.createCredentialRequestOptions(request);
    }

    @Override
    public PublicKeyCredentialUserEntity authenticate(RelyingPartyAuthenticationRequest request) {
        String credentialId = request.getPublicKey().getRawId().toBase64UrlString();
        return transactions.execute(transaction -> {
            jdbc.queryForList(LOCK_CREDENTIAL, String.class, credentialId);
            return delegate.authenticate(request);
        });
    }

    private MemberAuthentication lockOpenSession(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        HttpSession session = request.getSession(false);
        if (!(authentication instanceof MemberAuthentication member)
                || session == null
                || !registrations.lockIfOpen(Claims.of(member, request))
                || !sessions.isStored(session.getId())) {
            throw new SessionEndedException();
        }
        return member;
    }

    private static HttpServletRequest currentRequest() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
    }
}
