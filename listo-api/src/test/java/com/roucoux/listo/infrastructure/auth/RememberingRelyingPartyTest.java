package com.roucoux.listo.infrastructure.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SessionClaim;
import com.roucoux.listo.domain.port.in.RegisterPasskeyUseCase;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialCreationOptionsRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyRegistrationRequest;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class RememberingRelyingPartyTest {

    private final WebAuthnRelyingPartyOperations delegate = mock();
    private final RegisterPasskeyUseCase registrations = mock();
    private final MemberSessions sessions = mock();
    private final RememberingRelyingParty relyingParty = new RememberingRelyingParty(
            delegate, TransactionOperations.withoutTransaction(), registrations, sessions, mock(JdbcOperations.class));
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final UUID memberId = UUID.randomUUID();
    private final RecoveryEntry entry = new RecoveryEntry("a".repeat(64));

    @BeforeEach
    void openARecoverySession() {
        request.getSession(true);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        SecurityContextHolder.getContext().setAuthentication(new EnrollingAuthentication("Alex", memberId, entry));
    }

    @AfterEach
    void forgetIt() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void storesTheKeyThenConsumesTheCodeAndEndsTheOtherSessions() {
        RelyingPartyRegistrationRequest registration = mock();
        CredentialRecord stored = mock();
        when(stored.getCredentialId()).thenReturn(Bytes.random());
        when(delegate.registerCredential(registration)).thenReturn(stored);
        stillOpen(true);

        assertThat(relyingParty.registerCredential(registration)).isSameAs(stored);

        var order = inOrder(delegate, registrations, sessions);
        order.verify(delegate).registerCredential(registration);
        order.verify(registrations).registered(memberId, entry);
        order.verify(sessions).endOthers("Alex", request.getSession().getId());
    }

    @Test
    void storesNothingForASessionThatMayNoLongerRegister() {
        RelyingPartyRegistrationRequest registration = mock();
        stillOpen(false);

        assertThatThrownBy(() -> relyingParty.registerCredential(registration))
                .isInstanceOf(SessionEndedException.class);

        verify(delegate, never()).registerCredential(registration);
    }

    @Test
    void createsNoOptionsOnceTheSessionIsGone() {
        PublicKeyCredentialCreationOptionsRequest options = mock();
        when(registrations.lockIfOpen(new SessionClaim(memberId, "Alex", true, entry, null, null)))
                .thenReturn(true);

        assertThatThrownBy(() -> relyingParty.createPublicKeyCredentialCreationOptions(options))
                .isInstanceOf(SessionEndedException.class);

        verify(delegate, never()).createPublicKeyCredentialCreationOptions(options);
    }

    private void stillOpen(boolean open) {
        when(registrations.lockIfOpen(new SessionClaim(memberId, "Alex", true, entry, null, null)))
                .thenReturn(open);
        when(sessions.isStored(request.getSession().getId())).thenReturn(true);
    }
}
