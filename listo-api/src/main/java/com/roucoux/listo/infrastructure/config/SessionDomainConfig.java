package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import com.roucoux.listo.domain.service.MemberService;
import com.roucoux.listo.domain.service.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class SessionDomainConfig {

    @Bean
    MemberService memberService(MemberRepositoryPort members) {
        return new MemberService(members);
    }

    @Bean
    SessionService sessionService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            InvitationRepositoryPort invitations,
            PasskeyRepositoryPort passkeys) {
        return new SessionService(members, households, invitations, passkeys);
    }
}
