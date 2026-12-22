package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import com.roucoux.listo.domain.service.PasskeyService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AccountDomainConfig {

    @Bean
    PasskeyService passkeyService(MemberRepositoryPort members, PasskeyRepositoryPort passkeys) {
        return new PasskeyService(members, passkeys);
    }
}
