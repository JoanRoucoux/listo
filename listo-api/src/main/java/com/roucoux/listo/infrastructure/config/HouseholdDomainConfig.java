package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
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
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListEventPort events,
            Clock clock,
            RandomGenerator random) {
        return new HouseholdService(members, households, invitations, articles, lists, events, clock, random);
    }
}
