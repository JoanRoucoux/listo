package com.roucoux.listo.infrastructure.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

class RecoveryThrottleFilter extends OncePerRequestFilter {

    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private static final RequestMatcher RECOVERY =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/recovery");

    private final RecoveryThrottle throttle;
    private final ProblemResponses problems;

    RecoveryThrottleFilter(RecoveryThrottle throttle, ProblemResponses problems) {
        this.throttle = throttle;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!RECOVERY.matches(request)) {
            chain.doFilter(request, response);
            return;
        }
        Duration remaining = throttle.admit(request.getRemoteAddr());
        if (remaining.isZero()) {
            chain.doFilter(request, response);
            return;
        }
        response.setHeader(
                HttpHeaders.RETRY_AFTER,
                Long.toString((remaining.toNanos() + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND));
        problems.write(response, HttpStatus.TOO_MANY_REQUESTS);
    }
}
