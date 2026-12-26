package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import com.roucoux.listo.domain.service.CatalogueService;
import com.roucoux.listo.domain.service.ListAdditionService;
import com.roucoux.listo.domain.service.ShoppingListService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ShoppingListDomainConfig {

    @Bean
    CatalogueService catalogueService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListRecipeRepositoryPort listRecipes,
            RecipeRepositoryPort recipes,
            ListEventPort events,
            Clock clock) {
        return new CatalogueService(members, households, articles, lists, listRecipes, recipes, events, clock);
    }

    @Bean
    ShoppingListService shoppingListService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListRecipeRepositoryPort listRecipes,
            RecipeRepositoryPort recipes,
            ListEventPort events,
            Clock clock) {
        return new ShoppingListService(members, households, articles, lists, listRecipes, recipes, events, clock);
    }

    @Bean
    ListAdditionService listAdditionService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListRecipeRepositoryPort listRecipes,
            RecipeRepositoryPort recipes,
            ListEventPort events,
            Clock clock) {
        return new ListAdditionService(members, households, articles, lists, listRecipes, recipes, events, clock);
    }
}
