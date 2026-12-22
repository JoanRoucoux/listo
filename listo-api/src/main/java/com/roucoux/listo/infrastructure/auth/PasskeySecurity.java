package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.RegisterPasskeyUseCase;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthenticationFilter;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthenticationProvider;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.security.web.webauthn.registration.PublicKeyCredentialCreationOptionsRepository;

@Configuration(proxyBeanMethods = false)
@Import(WebAuthnConfig.class)
public class PasskeySecurity {

    @Bean
    UserDetailsService userDetailsService(FindMemberUseCase members) {
        return new MemberUserDetailsService(members);
    }

    public void configure(
            HttpSecurity http,
            WebAuthnRelyingPartyOperations relyingParty,
            UserDetailsService userDetailsService,
            FindMemberUseCase members,
            PublicKeyCredentialCreationOptionsRepository creationOptions,
            AuthenticationEventPublisher eventPublisher,
            ProblemResponses problems,
            Duration sessionLifetime,
            Duration pendingLifetime)
            throws Exception {
        http.webAuthn(webAuthn -> webAuthn.disableDefaultRegistrationPage(true)
                        .withObjectPostProcessor(new ObjectPostProcessor<WebAuthnAuthenticationFilter>() {
                            @Override
                            public <O extends WebAuthnAuthenticationFilter> O postProcess(O filter) {
                                ProviderManager manager = new ProviderManager(new PasskeyAuthenticationProvider(
                                        new WebAuthnAuthenticationProvider(relyingParty, userDetailsService), members));
                                if (eventPublisher != null) {
                                    manager.setAuthenticationEventPublisher(eventPublisher);
                                }
                                filter.setAuthenticationManager(manager);
                                filter.setSessionAuthenticationStrategy(
                                        http.getSharedObject(SessionAuthenticationStrategy.class));
                                filter.setAuthenticationFailureHandler((request, response, failure) ->
                                        problems.write(response, HttpStatus.UNAUTHORIZED));
                                return filter;
                            }
                        }))
                .sessionManagement(sessions -> sessions.addSessionAuthenticationStrategy(
                        new SignedInSessions(creationOptions, sessionLifetime, pendingLifetime)));
    }

    public void guard(
            HttpSecurity http,
            RegisterPasskeyUseCase registrations,
            RecoveryThrottle throttle,
            ProblemResponses problems) {
        http.addFilterAfter(new EnrolmentSessionGuard(registrations, problems), SecurityContextHolderFilter.class)
                .addFilterBefore(
                        new RecoveryThrottleFilter(throttle, problems), UsernamePasswordAuthenticationFilter.class);
    }

    public RequestMatcher signedInLogout() {
        RequestMatcher logout = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/logout");
        return request -> {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            return logout.matches(request)
                    && (Authorities.holds(authentication, Authorities.ENROLLING)
                            || Authorities.holds(authentication, Authorities.MEMBER));
        };
    }
}
