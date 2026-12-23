package com.roucoux.listo.adapter.persistence.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.Cookings;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Ingredient;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.RecipeLabel;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.Unit;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({
    MemberPersistenceAdapter.class,
    HouseholdPersistenceAdapter.class,
    ArticlePersistenceAdapter.class,
    ShoppingListPersistenceAdapter.class,
    RecipePersistenceAdapter.class,
    ListRecipePersistenceAdapter.class
})
class RecipePersistenceIT {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    static {
        POSTGRES.start();
    }

    @Autowired
    private MemberPersistenceAdapter members;

    @Autowired
    private HouseholdPersistenceAdapter households;

    @Autowired
    private ArticlePersistenceAdapter articles;

    @Autowired
    private ShoppingListPersistenceAdapter lists;

    @Autowired
    private RecipePersistenceAdapter recipes;

    @Autowired
    private ListRecipePersistenceAdapter listRecipes;

    private Store store() {
        UUID household = UUID.randomUUID();
        households.save(new Household(household, "Maison", NOW));
        Store store = new Store(UUID.randomUUID(), household, "Marché", NOW, List.of(Aisle.FRESH));
        households.save(store);
        return store;
    }

    private Member member(UUID household) {
        String name = "Alex" + UUID.randomUUID().toString().substring(0, 8);
        Member member = new Member(UUID.randomUUID(), "Alex", name, household, null, NOW, NOW);
        members.save(member);
        return member;
    }

    private Article article(UUID household, String name) {
        Article article = new Article(UUID.randomUUID(), household, name, Aisle.FRESH, Unit.PIECE, null, 1, 0);
        articles.save(article);
        return article;
    }

    private static Recipe recipe(UUID household, UUID author, String name, UUID article) {
        return new Recipe(
                UUID.randomUUID(),
                household,
                name,
                4,
                null,
                List.of(RecipeLabel.VEGETARIAN, RecipeLabel.OVEN),
                null,
                author,
                NOW,
                List.of(
                        new Ingredient(article, Measure.WEIGHT, new BigDecimal("12.50")),
                        new Ingredient(article, Measure.PINCH, null)),
                List.of("Couper.", "Cuire."));
    }

    @Test
    void keepsRecipesWithTheirIngredientsStepsAndCookings() {
        UUID home = store().householdId();
        UUID other = store().householdId();
        Member alex = member(home);
        Article cider = article(home, "Cidre");
        Recipe recipe = recipe(home, alex.id(), "Tarte", cider.id());

        UUID creation = UUID.randomUUID();
        recipes.save(recipe);
        recipes.markCreatedBy(recipe.id(), creation);

        assertThat(recipes.findCreatedBy(home, creation)).contains(recipe.id());
        assertThat(recipes.findCreatedBy(other, creation)).isEmpty();
        assertThat(recipes.findRecipes(home)).containsExactly(recipe);
        assertThat(recipes.findRecipe(home, recipe.id())).contains(recipe);
        assertThat(recipes.findRecipe(other, recipe.id())).isEmpty();
        assertThat(recipes.countRecipes(home)).isEqualTo(1);
        Recipe changed = new Recipe(
                recipe.id(),
                home,
                "Flan",
                2,
                15,
                List.of(),
                "https://example.org",
                alex.id(),
                NOW,
                List.of(new Ingredient(cider.id(), Measure.PIECE, BigDecimal.ONE)),
                List.of());
        recipes.save(changed);
        assertThat(recipes.findRecipes(home)).containsExactly(changed);

        UUID mutation = UUID.randomUUID();
        recipes.saveCooking(home, recipe.id(), alex.id(), NOW, mutation, null);
        recipes.saveCooking(home, recipe.id(), alex.id(), NOW.plusSeconds(5), UUID.randomUUID(), null);
        assertThat(recipes.hasCooking(home, mutation)).isTrue();
        assertThat(recipes.hasCooking(other, mutation)).isFalse();
        assertThat(recipes.countCookings(List.of(recipe.id())))
                .containsExactly(new Cookings(recipe.id(), 2, NOW.plusSeconds(5)));

        recipes.removeRecipe(recipe.id(), NOW);
        assertThat(recipes.findRecipes(home)).isEmpty();
        assertThat(recipes.hasRemovedRecipe(home, recipe.id())).isTrue();
        assertThat(recipes.hasRemovedRecipe(other, recipe.id())).isFalse();
        assertThat(recipes.findCreatedBy(home, creation)).contains(recipe.id());
        assertThat(recipes.countRecipes(home)).isZero();
    }

    @Test
    void tellsWhetherALivingRecipeOfTheHouseholdUsesAnArticle() {
        UUID home = store().householdId();
        Member alex = member(home);
        Article cider = article(home, "Cidre");
        Article juice = article(home, "Jus");
        Recipe recipe = recipe(home, alex.id(), "Tarte", cider.id());
        recipes.save(recipe);

        assertThat(recipes.usesArticle(home, cider.id())).isTrue();
        assertThat(recipes.usesArticle(home, juice.id())).isFalse();
        assertThat(recipes.usesArticle(store().householdId(), cider.id())).isFalse();
        recipes.removeRecipe(recipe.id(), NOW);
        assertThat(recipes.usesArticle(home, cider.id())).isFalse();
    }

    @Test
    void tiesItemsToTheRecipesThatBroughtThem() {
        Store store = store();
        UUID home = store.householdId();
        Member alex = member(home);
        Article cider = article(home, "Cidre");
        assertThat(articles.findArticleNamed(home, "CÏDRE")).contains(cider);
        Recipe recipe = recipe(home, alex.id(), "Tarte", cider.id());
        recipes.save(recipe);
        ShoppingList list = ShoppingList.open(store.id(), NOW);
        lists.save(list);
        ListItem item = ListItem.create(list.id(), cider.id(), 2, alex.id(), NOW);
        lists.save(item);
        assertThat(listRecipes.findActiveListsWith(home, recipe.id())).isEmpty();

        listRecipes.saveListRecipe(list.id(), new ListRecipe(recipe.id(), null, 6, NOW));
        listRecipes.saveShare(new Share(item.id(), recipe.id(), 2));

        assertThat(listRecipes.findListRecipes(list.id()))
                .containsExactly(new ListRecipe(recipe.id(), "Tarte", 6, NOW));
        assertThat(listRecipes.findShares(list.id())).containsExactly(new Share(item.id(), recipe.id(), 2));
        assertThat(listRecipes.findActiveListsWith(home, recipe.id())).containsExactly(list);
        listRecipes.saveShare(new Share(item.id(), recipe.id(), 1));
        assertThat(listRecipes.findShares(list.id())).containsExactly(new Share(item.id(), recipe.id(), 1));
        listRecipes.deleteShare(item.id(), recipe.id());
        assertThat(listRecipes.findShares(list.id())).isEmpty();
        listRecipes.saveShare(new Share(item.id(), recipe.id(), 1));
        listRecipes.deleteShares(item.id());
        assertThat(listRecipes.findShares(list.id())).isEmpty();
        listRecipes.deleteListRecipe(list.id(), recipe.id());
        assertThat(listRecipes.findListRecipes(list.id())).isEmpty();

        UUID mutation = UUID.randomUUID();
        lists.saveMutation(home, mutation, null, NOW);
        assertThat(lists.hasMutation(home, mutation)).isTrue();
        assertThat(lists.findMutatedArticle(home, mutation)).isEmpty();
        listRecipes.saveCupboardCheck(home, NOW, 3);
    }
}
