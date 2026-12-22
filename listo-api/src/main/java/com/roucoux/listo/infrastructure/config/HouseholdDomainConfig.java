package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.service.HouseholdService;
import java.time.Clock;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class HouseholdDomainConfig {

    @Bean
    HouseholdService householdService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            InvitationRepositoryPort invitations,
            Clock clock,
            RandomGenerator random) {
        return new HouseholdService(members, households, invitations, clock, random);
    }
}
