package com.roucoux.listo.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MealRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.NotebookFactsPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipePagePort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.security.SecureRandom;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class DomainConfigTest {

    private final MemberRepositoryPort members = mock();
    private final InvitationRepositoryPort invitations = mock();
    private final HouseholdRepositoryPort households = mock();
    private final PasskeyRepositoryPort passkeys = mock();
    private final ArticleRepositoryPort articles = mock();
    private final ShoppingListRepositoryPort lists = mock();
    private final ListEventPort events = mock();
    private final ListRecipeRepositoryPort listRecipes = mock();
    private final RecipeRepositoryPort recipes = mock();
    private final RecipePagePort pages = mock();
    private final MealRepositoryPort meals = mock();
    private final NotebookFactsPort facts = mock();

    @Test
    void wiresTheDomainServices() {
        TimeConfig time = new TimeConfig();
        EnrolmentDomainConfig enrolment = new EnrolmentDomainConfig();
        SessionDomainConfig session = new SessionDomainConfig();

        assertThat(time.randomGenerator()).isInstanceOf(SecureRandom.class);
        assertThat(enrolment.enrolmentService(
                        members, invitations, households, passkeys, time.clock(), time.randomGenerator(), "token"))
                .isNotNull();
        assertThat(enrolment.recoveryService(members, time.randomGenerator())).isNotNull();
        assertThat(enrolment.registrationService(members, passkeys)).isNotNull();
        assertThat(session.memberService(members)).isNotNull();
        assertThat(session.sessionService(members, households, invitations, passkeys))
                .isNotNull();
        assertThat(new AccountDomainConfig().passkeyService(members, passkeys)).isNotNull();
        assertThat(new HouseholdDomainConfig()
                        .householdService(
                                members,
                                households,
                                invitations,
                                articles,
                                lists,
                                time.clock(),
                                time.randomGenerator()))
                .isNotNull();
        assertThat(new StoreDomainConfig().storeService(members, households, lists, listRecipes, events, time.clock()))
                .isNotNull();
        ShoppingListDomainConfig shopping = new ShoppingListDomainConfig();
        assertThat(shopping.catalogueService(
                        members, households, articles, lists, listRecipes, recipes, events, time.clock()))
                .isNotNull();
        assertThat(shopping.shoppingListService(
                        members, households, articles, lists, listRecipes, recipes, events, time.clock()))
                .isNotNull();
        assertThat(shopping.listAdditionService(
                        members, households, articles, lists, listRecipes, recipes, events, time.clock()))
                .isNotNull();
        RecipeDomainConfig cooking = new RecipeDomainConfig();
        assertThat(cooking.recipeService(
                        members,
                        households,
                        articles,
                        recipes,
                        listRecipes,
                        lists,
                        events,
                        meals,
                        time.clock(),
                        time.zone()))
                .isNotNull();
        assertThat(time.zone()).isEqualTo(ZoneId.of("Europe/Paris"));
        assertThat(new MenuDomainConfig()
                        .menuService(
                                members, households, meals, recipes, listRecipes, events, time.clock(), time.zone()))
                .isNotNull();
        assertThat(new HistoryDomainConfig().historyService(members, households, articles, lists))
                .isNotNull();
        assertThat(new NotebookDomainConfig().notebookService(members, facts, time.clock(), time.zone()))
                .isNotNull();
        assertThat(cooking.recipeImportService(members, articles, pages)).isNotNull();
    }

    @Test
    void refusesABlankFounderToken() {
        TimeConfig time = new TimeConfig();

        assertThatThrownBy(() -> new EnrolmentDomainConfig()
                        .enrolmentService(
                                members, invitations, households, passkeys, time.clock(), time.randomGenerator(), " "))
                .isInstanceOf(IllegalStateException.class);
    }
}
