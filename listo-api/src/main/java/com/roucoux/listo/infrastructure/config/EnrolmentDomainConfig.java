package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import com.roucoux.listo.domain.service.EnrolmentService;
import com.roucoux.listo.domain.service.RecoveryService;
import com.roucoux.listo.domain.service.RegistrationService;
import java.time.Clock;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class EnrolmentDomainConfig {

    @Bean
    EnrolmentService enrolmentService(
            MemberRepositoryPort members,
            InvitationRepositoryPort invitations,
            HouseholdRepositoryPort households,
            PasskeyRepositoryPort passkeys,
            Clock clock,
            RandomGenerator random,
            @Value("${app.founder-token}") String founderToken) {
        return new EnrolmentService(members, invitations, households, passkeys, clock, random, founderToken);
    }

    @Bean
    RegistrationService registrationService(MemberRepositoryPort members, PasskeyRepositoryPort passkeys) {
        return new RegistrationService(members, passkeys);
    }

    @Bean
    RecoveryService recoveryService(MemberRepositoryPort members, RandomGenerator random) {
        return new RecoveryService(members, random);
    }
}
