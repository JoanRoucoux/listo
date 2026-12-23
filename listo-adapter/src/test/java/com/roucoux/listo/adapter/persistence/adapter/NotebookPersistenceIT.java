package com.roucoux.listo.adapter.persistence.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.NotebookFacts;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.Unit;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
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
    ListRecipePersistenceAdapter.class,
    RecipePersistenceAdapter.class,
    MealPersistenceAdapter.class,
    NotebookPersistenceAdapter.class
})
class NotebookPersistenceIT {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    private static final Instant BEFORE = NOW.minusSeconds(3600);
    private static final LocalDate MONDAY = LocalDate.parse("2027-03-22");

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
    private ListRecipePersistenceAdapter listRecipes;

    @Autowired
    private RecipePersistenceAdapter recipes;

    @Autowired
    private MealPersistenceAdapter meals;

    @Autowired
    private NotebookPersistenceAdapter notebook;

    @Autowired
    private TestEntityManager entities;

    private void reload() {
        entities.flush();
        entities.clear();
    }

    private Store store(UUID household, String name) {
        Store store = new Store(UUID.randomUUID(), household, name, BEFORE, List.of(Aisle.FRESH, Aisle.BAKERY));
        households.save(store);
        return store;
    }

    private UUID household() {
        UUID household = UUID.randomUUID();
        households.save(new Household(household, "Maison", BEFORE));
        return household;
    }

    private Member member(UUID household, Instant enrolledAt) {
        Member member = new Member(
                UUID.randomUUID(), "Alex", UUID.randomUUID().toString(), household, null, BEFORE, enrolledAt);
        members.save(member);
        return member;
    }

    private UUID article(UUID household, String name) {
        Article article = Article.create(household, new NewArticle(name, Aisle.FRESH, Unit.PIECE));
        articles.save(article);
        return article.id();
    }

    private Recipe recipe(Member author, String source) {
        Recipe recipe = new Recipe(
                UUID.randomUUID(),
                author.householdId(),
                "Soupe",
                4,
                null,
                List.of(),
                source,
                author.id(),
                BEFORE,
                List.of(),
                List.of());
        recipes.save(recipe);
        return recipe;
    }

    @Test
    void readsTheFactsOfAHouseholdAndNoOther() {
        UUID home = household();
        Member alex = member(home, BEFORE);
        Member sam = member(home, NOW);
        member(home, null);
        Store market = store(home, "Marché");
        Store halls = store(home, "Halles");
        households.replaceAisles(market.id(), List.of(Aisle.BAKERY, Aisle.FRESH), BEFORE);
        households.replaceAisles(market.id(), List.of(Aisle.FRESH, Aisle.BAKERY), NOW);
        households.rename(market.id(), "Marché couvert");
        households.remove(halls.id(), NOW);
        ShoppingList list = new ShoppingList(UUID.randomUUID(), market.id(), 1, BEFORE, BEFORE, NOW, 2, 1, 0);
        lists.save(list);
        for (Member member : List.of(alex, sam, sam)) {
            lists.save(
                    ListItem.create(list.id(), article(home, UUID.randomUUID().toString()), 1, alex.id(), BEFORE)
                            .takenBy(member.id(), NOW));
        }
        lists.save(ListItem.create(list.id(), article(home, "Reste"), 1, alex.id(), BEFORE));
        ShoppingList untouched =
                new ShoppingList(UUID.randomUUID(), halls.id(), 1, BEFORE, null, NOW, null, null, null);
        lists.save(untouched);
        lists.save(ShoppingList.open(market.id(), NOW));
        Recipe written = recipe(alex, null);
        Recipe imported = recipe(alex, "https://example.org/soupe");
        recipes.markSourced(written.id(), NOW);
        recipes.markSourced(written.id(), NOW.plusSeconds(60));
        recipes.save(new Recipe(
                written.id(), home, "Velouté", 4, null, List.of(), null, alex.id(), BEFORE, List.of(), List.of()));
        recipes.removeRecipe(imported.id(), NOW);
        recipes.saveCooking(home, imported.id(), alex.id(), NOW, UUID.randomUUID(), null);
        Meal meal = new Meal(
                UUID.randomUUID(), home, written.id(), MONDAY, MealSlot.NOON, 2, UUID.randomUUID(), BEFORE, NOW, NOW);
        meals.save(meal);
        Meal former = meal.formerShape();
        meals.save(former);
        meals.removeMeal(former.id(), NOW);
        listRecipes.saveCupboardCheck(home, NOW, 4);

        UUID other = household();
        Member neighbour = member(other, NOW);
        lists.save(new ShoppingList(UUID.randomUUID(), store(other, "Marché").id(), 1, BEFORE, null, NOW, 0, 0, 0));
        recipe(neighbour, null);
        listRecipes.saveCupboardCheck(other, NOW, 9);
        reload();

        NotebookFacts facts = notebook.read(home);

        assertThat(facts.enrolments()).containsExactlyInAnyOrder(BEFORE, NOW);
        assertThat(facts.lists())
                .containsExactlyInAnyOrder(
                        new NotebookFacts.FinishedList(BEFORE, NOW, 1, 3, 2),
                        new NotebookFacts.FinishedList(null, NOW, null, 0, 0));
        assertThat(facts.stores())
                .containsExactlyInAnyOrder(
                        new NotebookFacts.StoreHistory(BEFORE, BEFORE), new NotebookFacts.StoreHistory(BEFORE, null));
        assertThat(facts.recipes())
                .containsExactlyInAnyOrder(
                        new NotebookFacts.RecipeHistory(written.id(), BEFORE, NOW, null),
                        new NotebookFacts.RecipeHistory(imported.id(), BEFORE, BEFORE, NOW));
        assertThat(facts.cookings()).containsExactly(new NotebookFacts.Cooked(imported.id(), NOW));
        assertThat(facts.meals())
                .containsExactlyInAnyOrder(
                        new NotebookFacts.MealHistory(meal, null), new NotebookFacts.MealHistory(former, NOW));
        assertThat(facts.cupboard()).containsExactly(new NotebookFacts.CupboardSkip(NOW, 4));
    }
}
