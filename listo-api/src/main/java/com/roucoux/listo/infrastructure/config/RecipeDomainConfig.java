package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MealRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipePagePort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import com.roucoux.listo.domain.service.RecipeImportService;
import com.roucoux.listo.domain.service.RecipeService;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class RecipeDomainConfig {

    @Bean
    RecipeService recipeService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            RecipeRepositoryPort recipes,
            ListRecipeRepositoryPort listRecipes,
            ShoppingListRepositoryPort lists,
            ListEventPort events,
            MealRepositoryPort meals,
            Clock clock,
            ZoneId zone) {
        return new RecipeService(
                members, households, articles, recipes, listRecipes, lists, events, meals, clock, zone);
    }

    @Bean
    RecipeImportService recipeImportService(
            MemberRepositoryPort members, ArticleRepositoryPort articles, RecipePagePort pages) {
        return new RecipeImportService(members, articles, pages);
    }
}
