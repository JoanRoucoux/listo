package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import com.roucoux.listo.domain.service.StoreService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class StoreDomainConfig {

    @Bean
    StoreService storeService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ShoppingListRepositoryPort lists,
            ListRecipeRepositoryPort listRecipes,
            ListEventPort events,
            Clock clock) {
        return new StoreService(members, households, lists, listRecipes, events, clock);
    }
}
