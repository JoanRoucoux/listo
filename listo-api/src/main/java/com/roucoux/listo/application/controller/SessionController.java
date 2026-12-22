package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.SessionRestMapper;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.port.in.DescribeSessionUseCase;
import com.roucoux.listo.generated.api.SessionApi;
import com.roucoux.listo.generated.model.Session;
import com.roucoux.listo.infrastructure.auth.Authorities;
import com.roucoux.listo.infrastructure.auth.EnrollingAuthentication;
import com.roucoux.listo.infrastructure.auth.SessionAccess;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SessionController implements SessionApi {

    private final DescribeSessionUseCase sessions;
    private final SessionRestMapper mapper;
    private final SessionAccess access;
    private final HttpServletRequest request;
    private final HttpServletResponse response;

    SessionController(
            DescribeSessionUseCase sessions,
            SessionRestMapper mapper,
            SessionAccess access,
            HttpServletRequest request,
            HttpServletResponse response) {
        this.sessions = sessions;
        this.mapper = mapper;
        this.access = access;
        this.request = request;
        this.response = response;
    }

    @Override
    public ResponseEntity<Session> getSession() {
        Authentication authentication = CurrentMember.authentication();
        boolean enrolling = !Authorities.holds(authentication, Authorities.MEMBER);
        RecoveryEntry recovery = authentication instanceof EnrollingAuthentication limited ? limited.recovery() : null;
        if (!enrolling) {
            access.renewCookie(request, response);
        }
        String ownPasskey = access.ownPasskey(authentication, request);
        return ResponseEntity.ok(
                mapper.toSession(sessions.describe(CurrentMember.id(), enrolling, recovery, ownPasskey)));
    }
}
