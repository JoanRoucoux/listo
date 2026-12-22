package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryEntry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.registration.PublicKeyCredentialCreationOptionsRepository;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.stereotype.Component;

@Component
public class SessionAccess {

    private final SecurityContextRepository contexts = new HttpSessionSecurityContextRepository();
    private final MemberSessions members;
    private final PublicKeyCredentialUserEntityRepository userEntities;
    private final PublicKeyCredentialCreationOptionsRepository creationOptions;
    private final CookieSerializer cookies;
    private final Duration lifetime;

    SessionAccess(
            MemberSessions members,
            PublicKeyCredentialUserEntityRepository userEntities,
            PublicKeyCredentialCreationOptionsRepository creationOptions,
            CookieSerializer cookies,
            @Value("${app.security.session-lifetime}") Duration lifetime) {
        this.members = members;
        this.userEntities = userEntities;
        this.creationOptions = creationOptions;
        this.cookies = cookies;
        this.lifetime = lifetime;
    }

    public void openLimited(
            Member member, RecoveryEntry recovery, HttpServletRequest request, HttpServletResponse response) {
        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        request.getSession(true);
        save(new EnrollingAuthentication(member.username(), member.id(), recovery), request, response);
    }

    public void openFull(Member member, String passkeyId, HttpServletRequest request, HttpServletResponse response) {
        request.getSession();
        request.changeSessionId();
        HttpSession session = request.getSession();
        session.removeAttribute(SessionAttributes.REGISTERED_PASSKEY);
        creationOptions.save(request, response, null);
        session.setMaxInactiveInterval(Math.toIntExact(lifetime.toSeconds()));
        save(
                new PasskeyAuthentication(
                        member.id(),
                        userEntities.findByUsername(member.username()),
                        List.of(new SimpleGrantedAuthority(Authorities.MEMBER)),
                        passkeyId),
                request,
                response);
    }

    public String ownPasskey(Authentication authentication, HttpServletRequest request) {
        return OwnPasskey.of(authentication, request);
    }

    public void endOtherSessions(String username, HttpServletRequest request) {
        HttpSession current = request.getSession(false);
        members.endOthers(username, current == null ? null : current.getId());
    }

    public void renewCookie(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            cookies.writeCookieValue(new CookieSerializer.CookieValue(request, response, session.getId()));
        }
    }

    private void save(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }
}
