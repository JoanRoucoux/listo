package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MealRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.service.MenuService;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class MenuDomainConfig {

    @Bean
    MenuService menuService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            MealRepositoryPort meals,
            RecipeRepositoryPort recipes,
            ListRecipeRepositoryPort listRecipes,
            ListEventPort events,
            Clock clock,
            ZoneId zone) {
        return new MenuService(members, households, meals, recipes, listRecipes, events, clock, zone);
    }
}
