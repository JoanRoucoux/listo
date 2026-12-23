package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.NotebookFactsPort;
import com.roucoux.listo.domain.service.NotebookService;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class NotebookDomainConfig {

    @Bean
    NotebookService notebookService(MemberRepositoryPort members, NotebookFactsPort facts, Clock clock, ZoneId zone) {
        return new NotebookService(members, facts, clock, zone);
    }
}
