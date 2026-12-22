package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.model.SessionClaim;
import com.roucoux.listo.domain.port.in.RegisterPasskeyUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.function.BooleanSupplier;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class SessionWatch {

    private final MemberSessions sessions;
    private final RegisterPasskeyUseCase registrations;
    private final Clock clock;

    SessionWatch(MemberSessions sessions, RegisterPasskeyUseCase registrations, Clock clock) {
        this.sessions = sessions;
        this.registrations = registrations;
        this.clock = clock;
    }

    public BooleanSupplier watch(Authentication authentication, HttpServletRequest request) {
        String sessionId = request.getSession(false).getId();
        SessionClaim claim = Claims.of((MemberAuthentication) authentication, request);
        return () -> sessions.isLive(sessionId, clock.instant()) && registrations.isOpen(claim);
    }
}
