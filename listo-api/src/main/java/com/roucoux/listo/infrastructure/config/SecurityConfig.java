package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.RegisterPasskeyUseCase;
import com.roucoux.listo.infrastructure.auth.Authorities;
import com.roucoux.listo.infrastructure.auth.PasskeySecurity;
import com.roucoux.listo.infrastructure.auth.ProblemResponses;
import com.roucoux.listo.infrastructure.auth.RecoveryThrottle;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.FormLoginConfigurer;
import org.springframework.security.config.annotation.web.configurers.HttpBasicConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.security.web.webauthn.registration.PublicKeyCredentialCreationOptionsRepository;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@Import(PasskeySecurity.class)
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            PasskeySecurity passkeys,
            ProblemResponses problems,
            WebAuthnRelyingPartyOperations relyingParty,
            UserDetailsService userDetailsService,
            FindMemberUseCase members,
            RegisterPasskeyUseCase registrations,
            PublicKeyCredentialCreationOptionsRepository creationOptions,
            RecoveryThrottle throttle,
            ObjectProvider<AuthenticationEventPublisher> eventPublisher,
            @Value("${app.security.session-lifetime}") Duration sessionLifetime,
            @Value("${spring.session.timeout}") Duration pendingLifetime)
            throws Exception {
        passkeys.configure(
                http,
                relyingParty,
                userDetailsService,
                members,
                creationOptions,
                eventPublisher.getIfAvailable(),
                problems,
                sessionLifetime,
                pendingLifetime);
        passkeys.guard(http, registrations, throttle, problems);
        return http.csrf(CsrfConfigurer::spa)
                .formLogin(FormLoginConfigurer::disable)
                .httpBasic(HttpBasicConfigurer::disable)
                .requestCache(RequestCacheConfigurer::disable)
                .logout(logout -> logout.logoutRequestMatcher(passkeys.signedInLogout())
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value())))
                .exceptionHandling(exceptions -> exceptions
                        .defaultAuthenticationEntryPointFor(
                                (request, response, failure) -> problems.write(response, HttpStatus.UNAUTHORIZED),
                                request -> true)
                        .accessDeniedHandler(
                                (request, response, denial) -> problems.write(response, HttpStatus.FORBIDDEN)))
                .authorizeHttpRequests(requests -> requests.requestMatchers("/actuator/health/**")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/enrolments/preview",
                                "/enrolments",
                                "/recovery",
                                "/webauthn/authenticate/options",
                                "/login/webauthn")
                        .permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/webauthn/register/**")
                        .denyAll()
                        .requestMatchers(HttpMethod.GET, "/session")
                        .hasAnyAuthority(Authorities.ENROLLING, Authorities.MEMBER)
                        .requestMatchers(HttpMethod.POST, "/webauthn/register/options", "/webauthn/register", "/logout")
                        .hasAnyAuthority(Authorities.ENROLLING, Authorities.MEMBER)
                        .requestMatchers(HttpMethod.POST, "/enrolments/completion")
                        .hasAuthority(Authorities.ENROLLING)
                        .anyRequest()
                        .hasAuthority(Authorities.MEMBER))
                .build();
    }

    @Bean
    ProblemResponses problemResponses(JsonMapper json) {
        return new ProblemResponses(json);
    }

    @Bean
    RecoveryThrottle recoveryThrottle(Clock clock) {
        return new RecoveryThrottle(clock);
    }
}
