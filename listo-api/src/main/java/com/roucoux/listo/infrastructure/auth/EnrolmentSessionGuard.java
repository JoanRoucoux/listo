package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.port.in.RegisterPasskeyUseCase;
import com.webauthn4j.converter.exception.DataConversionException;
import com.webauthn4j.verifier.exception.VerificationException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.core.JacksonException;

class EnrolmentSessionGuard extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(EnrolmentSessionGuard.class);

    private static final RequestMatcher CREATION_OPTIONS =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/webauthn/register/options");

    private static final RequestMatcher REGISTRATION =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/webauthn/register");

    private final RegisterPasskeyUseCase registrations;
    private final ProblemResponses problems;

    EnrolmentSessionGuard(RegisterPasskeyUseCase registrations, ProblemResponses problems) {
        this.registrations = registrations;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof MemberAuthentication member
                && !registrations.isOpen(Claims.of(member, request))) {
            end(request);
            authentication = null;
        }
        if (authentication == null && CREATION_OPTIONS.matches(request)) {
            problems.write(response, HttpStatus.UNAUTHORIZED);
            return;
        }
        if (!REGISTRATION.matches(request) && !CREATION_OPTIONS.matches(request)) {
            chain.doFilter(request, response);
            return;
        }
        try {
            chain.doFilter(request, response);
            if (response.getStatus() == HttpStatus.BAD_REQUEST.value() && !response.isCommitted()) {
                problems.write(response, HttpStatus.BAD_REQUEST);
            }
        } catch (SessionEndedException ended) {
            end(request);
            problems.write(response, HttpStatus.UNAUTHORIZED);
        } catch (VerificationException
                | DataConversionException
                | JacksonException
                | IllegalArgumentException refused) {
            log.warn("passkey registration refused: {}", refused.getClass().getSimpleName());
            problems.write(response, HttpStatus.BAD_REQUEST);
        }
    }

    private static void end(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }
}
