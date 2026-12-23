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
import com.roucoux.listo.domain.model.PlannedRecipe;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.Shopping;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.Unit;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.TimeZone;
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
    RecipePersistenceAdapter.class,
    MealPersistenceAdapter.class
})
class MenuPersistenceIT {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);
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
    private RecipePersistenceAdapter recipes;

    @Autowired
    private MealPersistenceAdapter meals;

    @Autowired
    private TestEntityManager entities;

    private Store store() {
        UUID household = UUID.randomUUID();
        households.save(new Household(household, "Maison", NOW));
        Store store = new Store(UUID.randomUUID(), household, "Marché", NOW, List.of(Aisle.FRESH));
        households.save(store);
        return store;
    }

    private Recipe recipe(UUID household, String name) {
        Member author = new Member(UUID.randomUUID(), "Alex", UUID.randomUUID().toString(), household, null, NOW, NOW);
        members.save(author);
        Recipe recipe = new Recipe(
                UUID.randomUUID(), household, name, 6, null, List.of(), null, author.id(), NOW, List.of(), List.of());
        recipes.save(recipe);
        return recipe;
    }

    private Meal meal(Recipe recipe, LocalDate day, MealSlot slot) {
        Meal meal = new Meal(
                UUID.randomUUID(), recipe.householdId(), recipe.id(), day, slot, 2, UUID.randomUUID(), NOW, null, null);
        meals.save(meal);
        return meal;
    }

    private void reload() {
        entities.flush();
        entities.clear();
    }

    @Test
    void keepsTheMealsOfAHouseholdTheRemovedOnesAside() {
        TimeZone zone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"));
        try {
            UUID home = store().householdId();
            UUID other = store().householdId();
            Recipe soup = recipe(home, "Soupe");
            Meal monday = meal(soup, MONDAY, MealSlot.NOON);
            Meal sunday = meal(soup, MONDAY.plusDays(6), MealSlot.EVENING);
            meal(soup, MONDAY.plusDays(7), MealSlot.NOON);
            meal(recipe(other, "Riz"), MONDAY, MealSlot.NOON);
            reload();

            assertThat(meals.findMeals(home, MONDAY, MONDAY.plusDays(6))).containsExactlyInAnyOrder(monday, sunday);
            assertThat(meals.findMeal(home, monday.id())).contains(monday);
            assertThat(meals.findMeal(other, monday.id())).isEmpty();
            assertThat(meals.hasPlanned(home, monday.mutationId())).isTrue();
            assertThat(meals.hasPlanned(other, monday.mutationId())).isFalse();
            assertThat(meals.hasMealsOf(home, soup.id())).isTrue();
            assertThat(meals.hasMealsOf(other, soup.id())).isFalse();

            meals.save(monday.covering(3, NOW).cooked(NOW));
            reload();
            assertThat(meals.findMeal(home, monday.id()))
                    .contains(monday.covering(3, NOW).cooked(NOW));

            meals.removeMeal(monday.id(), NOW);
            reload();
            assertThat(meals.findMeal(home, monday.id())).isEmpty();
            assertThat(meals.findMeals(home, MONDAY, MONDAY)).isEmpty();
            assertThat(meals.hasPlanned(home, monday.mutationId())).isTrue();
        } finally {
            TimeZone.setDefault(zone);
        }
    }

    @Test
    void findsTheLatestPlannedDaysAndTheRecipesEvenRemoved() {
        UUID home = store().householdId();
        Recipe soup = recipe(home, "Soupe");
        meal(soup, MONDAY.minusDays(9), MealSlot.NOON);
        meal(soup, MONDAY.minusDays(2), MealSlot.NOON);
        meal(soup, MONDAY.minusDays(2), MealSlot.EVENING);
        Meal removed = meal(soup, MONDAY.minusDays(1), MealSlot.NOON);
        meal(soup, MONDAY, MealSlot.NOON);
        meals.removeMeal(removed.id(), NOW);
        recipes.removeRecipe(soup.id(), NOW);
        reload();

        assertThat(meals.findPlannedDaysBefore(home, MONDAY, 56))
                .containsExactly(MONDAY.minusDays(2), MONDAY.minusDays(9));
        assertThat(meals.findPlannedDaysBefore(home, MONDAY, 1)).containsExactly(MONDAY.minusDays(2));
        assertThat(recipes.findPlanned(home, List.of(soup.id())))
                .containsExactly(new PlannedRecipe(soup.id(), "Soupe", 6, true));
        assertThat(recipes.findPlanned(store().householdId(), List.of(soup.id())))
                .isEmpty();
    }

    @Test
    void findsTheFinishedListsTheirTakenItemsAndTheirTimes() {
        Store store = store();
        Member alex = new Member(UUID.randomUUID(), "Alex", "Alex", store.householdId(), null, NOW, NOW);
        members.save(alex);
        ShoppingList older = finished(store, NOW.minusSeconds(3600), alex, 2);
        ShoppingList newer = finished(store, NOW, alex, 1);
        ShoppingList active = ShoppingList.open(store.id(), NOW);
        lists.save(active);
        reload();

        assertThat(lists.findFinished(store.id(), 20)).containsExactly(newer, older);
        assertThat(lists.findFinished(store.id(), 20))
                .extracting(ShoppingList::carriedAgain)
                .containsOnly(2);
        assertThat(lists.findFinished(store.id(), 1)).containsExactly(newer);
        assertThat(lists.findFinished(store().id(), 20)).isEmpty();
        assertThat(lists.findTakenItems(List.of(older.id(), newer.id())))
                .hasSize(3)
                .allSatisfy(item -> assertThat(item.isTaken()).isTrue())
                .extracting(ListItem::carried)
                .containsOnly(0);
        assertThat(lists.findTakenItems(List.of())).isEmpty();
        assertThat(lists.findTimed(store.householdId(), 2))
                .containsExactly(new Shopping(older.startedAt(), older.finishedAt()));
        assertThat(lists.findTimed(store.householdId(), 3)).isEmpty();
    }

    private ShoppingList finished(Store store, Instant at, Member member, int taken) {
        ShoppingList list = new ShoppingList(
                UUID.randomUUID(), store.id(), 1, at.minusSeconds(60), at.minusSeconds(30), at, 4, 2, 1);
        lists.save(list);
        for (int number = 0; number < taken; number++) {
            lists.save(ListItem.create(list.id(), article(store, list.id() + " " + number), 1, member.id(), at)
                    .takenBy(member.id(), at));
        }
        lists.save(ListItem.create(list.id(), article(store, list.id() + " left"), 1, member.id(), at));
        return list;
    }

    private UUID article(Store store, String name) {
        Article article = Article.create(store.householdId(), new NewArticle(name, Aisle.FRESH, Unit.PIECE));
        articles.save(article);
        return article.id();
    }
}
