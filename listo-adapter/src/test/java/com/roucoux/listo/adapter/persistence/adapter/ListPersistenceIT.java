package com.roucoux.listo.adapter.persistence.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.Counting;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.Unit;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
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
    ListRecipePersistenceAdapter.class
})
class ListPersistenceIT {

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
    private ListRecipePersistenceAdapter listRecipes;

    @Autowired
    private TestEntityManager entities;

    private ListItem line(ShoppingList list, Article article, Member member, UUID recipe, boolean taken) {
        ListItem item = ListItem.create(list.id(), article.id(), 75, member.id(), NOW);
        lists.save(taken ? item.takenBy(member.id(), NOW) : item);
        if (recipe != null) {
            listRecipes.saveShare(new Share(item.id(), recipe, 75));
            listRecipes.saveListRecipe(list.id(), new ListRecipe(recipe, null, 4, NOW));
        }
        return item;
    }

    private ShoppingList opened(Store store, Instant finishedAt) {
        ShoppingList list = ShoppingList.open(store.id(), NOW);
        if (finishedAt != null) {
            list = list.finished(finishedAt, 0, 0, 0);
        }
        lists.save(list);
        return list;
    }

    @Test
    void stampsTheUnitOnTheLinesOfFinishedListsOfOneHouseholdOnce() {
        Store market = household();
        Store elsewhere = household();
        Member alex = member(market.householdId());
        Article cider = article(market.householdId(), "Cidre");
        ShoppingList past = opened(market, NOW);
        ShoppingList active = opened(market, null);
        ListItem bought = line(past, cider, alex, null, true);
        ListItem open = line(active, cider, alex, null, false);

        lists.keepCountingOfFinished(elsewhere.householdId(), cider.id(), new Counting(Unit.VOLUME, null));
        assertThat(lists.findItems(past.id())).extracting(ListItem::boughtAs).containsOnlyNulls();

        lists.keepCountingOfFinished(market.householdId(), cider.id(), new Counting(Unit.PACK, "bouteille"));
        lists.keepCountingOfFinished(market.householdId(), cider.id(), new Counting(Unit.PIECE, null));

        assertThat(lists.findTakenItems(List.of(past.id())))
                .extracting(ListItem::id, ListItem::boughtAs)
                .containsExactly(Tuple.tuple(bought.id(), new Counting(Unit.PACK, "bouteille")));
        assertThat(lists.findItems(active.id()))
                .extracting(ListItem::id, ListItem::boughtAs)
                .containsExactly(Tuple.tuple(open.id(), null));

        lists.save(lists.findItems(past.id()).getFirst().withQuantity(10));
        entities.flush();
        entities.clear();
        assertThat(lists.findItems(past.id()))
                .extracting(ListItem::boughtAs)
                .containsExactly(new Counting(Unit.PACK, "bouteille"));
    }

    @Test
    void findsTheRecipesListedInTheStoresThatAreThere() {
        Store market = household();
        Store lidl = store(market.householdId(), "Lidl", NOW.plusSeconds(1), List.of());
        Store gone = store(market.householdId(), "Biocoop", NOW.plusSeconds(2), List.of());
        Member alex = member(market.householdId());
        Article cider = article(market.householdId(), "Cidre");
        UUID here = UUID.randomUUID();
        UUID there = UUID.randomUUID();
        UUID lost = UUID.randomUUID();
        UUID archived = UUID.randomUUID();
        line(opened(market, null), cider, alex, here, true);
        line(opened(lidl, null), cider, alex, there, false);
        line(opened(gone, null), cider, alex, lost, false);
        line(opened(market, NOW), cider, alex, archived, true);
        households.remove(gone.id(), NOW);
        entities.flush();
        entities.clear();

        assertThat(listRecipes.findListedRecipes(market.householdId())).containsExactlyInAnyOrder(here, there);
        assertThat(listRecipes.findListedRecipes(household().householdId())).isEmpty();
    }

    @Test
    void findsWhenEachRecipeWasLastBought() {
        Store market = household();
        Member alex = member(market.householdId());
        Article cider = article(market.householdId(), "Cidre");
        UUID soup = UUID.randomUUID();
        UUID left = UUID.randomUUID();
        UUID old = UUID.randomUUID();
        UUID open = UUID.randomUUID();
        Instant since = NOW.minusSeconds(100);
        line(opened(market, since), cider, alex, soup, true);
        line(opened(market, NOW), cider, alex, soup, true);
        line(opened(market, NOW.plusSeconds(100)), cider, alex, soup, false);
        line(opened(market, NOW), cider, alex, left, false);
        line(opened(market, since.minusSeconds(1)), cider, alex, old, true);
        line(opened(market, null), cider, alex, open, true);
        entities.flush();
        entities.clear();

        assertThat(listRecipes.findBoughtRecipes(market.householdId(), since)).containsExactly(Map.entry(soup, NOW));
        assertThat(listRecipes.findBoughtRecipes(household().householdId(), since))
                .isEmpty();
    }

    @Test
    void copiesTheStarterCatalogueMostUsedFirstThenByName() {
        entities.getEntityManager()
                .createNativeQuery(
                        "insert into starter_article (name, folded_name, aisle, unit, pack_word, usual_quantity, uses)"
                                + " values ('Œufs', 'oeufs', 'fresh', 'piece', null, 6, 0),"
                                + " ('Ail', 'ail', 'fruits-vegetables', 'pack', 'tête', 1, 0),"
                                + " ('Lait', 'lait', 'fresh', 'volume', null, 100, 1)")
                .executeUpdate();
        UUID home = household().householdId();
        UUID other = household().householdId();

        articles.copyStarterCatalogue(home);

        assertThat(articles.findArticles(home)).extracting(Article::name).containsExactly("Lait", "Ail", "Œufs");
        assertThat(articles.findArticles(home).get(1)).satisfies(garlic -> {
            assertThat(garlic.aisle()).isEqualTo(Aisle.FRUITS_VEGETABLES);
            assertThat(garlic.unit()).isEqualTo(Unit.PACK);
            assertThat(garlic.packWord()).isEqualTo("tête");
            assertThat(garlic.usualQuantity()).isEqualTo(1);
        });
        assertThat(articles.findArticles(other)).isEmpty();
    }

    @Test
    void findsAnArticleInItsHouseholdOnly() {
        UUID home = household().householdId();
        UUID other = household().householdId();
        Article cider = article(home, "Cidre");

        assertThat(articles.findArticle(home, cider.id())).contains(cider);
        assertThat(articles.findArticle(other, cider.id())).isEmpty();
        assertThat(articles.findArticlesById(home, List.of(cider.id()))).containsExactly(cider);
        assertThat(articles.findArticlesById(other, List.of(cider.id()))).isEmpty();
        assertThat(articles.hasArticleNamed(home, "CÏDRE")).isTrue();
        assertThat(articles.hasArticleNamed(other, "Cidre")).isFalse();
        articles.save(cider.used(2));
        entities.flush();
        entities.clear();
        assertThat(articles.findArticle(home, cider.id())).map(Article::uses).contains(1);
    }

    @Test
    void hidesARemovedArticleFromTheCatalogueUntilItComesBack() {
        UUID home = household().householdId();
        UUID other = household().householdId();
        Article cider = article(home, "Cidre");

        articles.removeArticle(cider.id(), NOW);
        entities.clear();

        assertThat(articles.findArticles(home)).isEmpty();
        assertThat(articles.findKeptArticlesById(home, List.of(cider.id()))).isEmpty();
        assertThat(articles.findArticleNamed(home, "Cidre")).isEmpty();
        assertThat(articles.hasArticleNamed(home, "Cidre")).isFalse();
        assertThat(articles.findArticle(home, cider.id())).contains(cider);
        assertThat(articles.findArticlesById(home, List.of(cider.id()))).containsExactly(cider);
        assertThat(articles.findRemovedArticle(home, "CÏDRE", Unit.VOLUME)).contains(cider);
        assertThat(articles.findRemovedArticle(home, "Cidre", Unit.PIECE)).isEmpty();
        assertThat(articles.findRemovedArticle(other, "Cidre", Unit.VOLUME)).isEmpty();

        articles.save(cider.used(2));
        entities.flush();
        entities.clear();
        assertThat(articles.findArticles(home)).isEmpty();

        articles.restoreArticle(cider.id());
        entities.clear();
        assertThat(articles.findArticles(home)).containsExactly(cider.used(2));
        assertThat(articles.findKeptArticlesById(home, List.of(cider.id()))).containsExactly(cider.used(2));
        assertThat(articles.findRemovedArticle(home, "Cidre", Unit.VOLUME)).isEmpty();
    }

    @Test
    void bringsBackTheArticleRemovedLastAmongThoseOfOneName() {
        UUID home = household().householdId();
        Article first = article(home, "Cidre");
        articles.removeArticle(first.id(), NOW);
        Article cordial = article(home, "Sirop");
        articles.save(cordial.corrected("Cidre", Aisle.DRINKS));
        articles.removeArticle(cordial.id(), NOW.plusSeconds(1));
        entities.flush();
        entities.clear();

        assertThat(articles.findRemovedArticle(home, "Cidre", Unit.VOLUME))
                .map(Article::id)
                .contains(cordial.id());
    }

    @Test
    void findsTheActiveListsThatShowAnArticleInTheStoresThatAreThere() {
        Store market = household();
        Store lidl = store(market.householdId(), "Lidl", NOW.plusSeconds(1), List.of());
        Store gone = store(market.householdId(), "Biocoop", NOW.plusSeconds(2), List.of());
        Member alex = member(market.householdId());
        Article cider = article(market.householdId(), "Cidre");
        ShoppingList archived = ShoppingList.open(lidl.id(), NOW).finished(NOW, 0, 0, 0);
        lists.save(archived);
        ShoppingList shown = ShoppingList.open(market.id(), NOW);
        lists.save(shown);
        ShoppingList without = ShoppingList.open(lidl.id(), NOW);
        lists.save(without);
        ShoppingList removed = ShoppingList.open(gone.id(), NOW);
        lists.save(removed);
        for (ShoppingList list : List.of(archived, shown, removed)) {
            lists.save(
                    ListItem.create(list.id(), cider.id(), 75, alex.id(), NOW).takenBy(alex.id(), NOW));
        }
        households.remove(gone.id(), NOW);
        entities.flush();
        entities.clear();

        assertThat(lists.findActiveListsShowing(market.householdId(), cider.id()))
                .containsExactly(shown);
        assertThat(lists.findActiveListsShowing(household().householdId(), cider.id()))
                .isEmpty();
    }

    @Test
    void keepsTheActiveListItsItemsAndTheFinishedOnes() {
        Store store = household();
        Member alex = member(store.householdId());
        Article cider = article(store.householdId(), "Cidre");
        ShoppingList first = ShoppingList.open(store.id(), NOW);
        lists.save(first);
        ListItem item = ListItem.create(first.id(), cider.id(), 75, alex.id(), NOW);
        lists.save(item);

        assertThat(lists.findActive(store.id())).isEqualTo(first);
        assertThat(lists.hasFinished(store.householdId())).isFalse();
        lists.save(item.takenBy(alex.id(), NOW));
        assertThat(lists.findItems(first.id())).containsExactly(item.takenBy(alex.id(), NOW));

        lists.save(first.finished(NOW, 0, 0, 0));
        ShoppingList next = ShoppingList.open(store.id(), NOW);
        lists.save(next);
        lists.save(item.movedTo(next.id()));
        entities.flush();
        entities.clear();

        assertThat(lists.findActive(store.id())).isEqualTo(next);
        assertThat(lists.hasFinished(store.householdId())).isTrue();
        assertThat(lists.hasFinished(household().householdId())).isFalse();
        assertThat(lists.findItems(first.id())).isEmpty();
        lists.deleteItem(item.id());
        assertThat(lists.findItems(next.id())).isEmpty();
    }

    @Test
    void remembersAMutationPerHouseholdUntilItIsOld() {
        Store home = household();
        Store other = household();
        Article cider = article(home.householdId(), "Cidre");
        UUID mutation = UUID.randomUUID();
        lists.saveMutation(home.householdId(), mutation, cider.id(), NOW);

        assertThat(lists.findMutatedArticle(home.householdId(), mutation)).contains(cider.id());
        assertThat(lists.findMutatedArticle(other.householdId(), mutation)).isEmpty();
        lists.deleteMutationsBefore(home.householdId(), NOW);
        assertThat(lists.findMutatedArticle(home.householdId(), mutation)).contains(cider.id());
        lists.deleteMutationsBefore(home.householdId(), NOW.plusSeconds(1));
        assertThat(lists.findMutatedArticle(home.householdId(), mutation)).isEmpty();
    }

    @Test
    void locksTheHouseholdAndReplacesTheAislesOfAStore() {
        Store store = household();
        entities.flush();

        households.lock(store.householdId());
        households.replaceAisles(store.id(), List.of(Aisle.BAKERY, Aisle.FRESH, Aisle.DRINKS), NOW);
        entities.flush();
        entities.clear();

        assertThat(households.findStore(store.householdId(), store.id()))
                .map(Store::aisles)
                .contains(List.of(Aisle.BAKERY, Aisle.FRESH, Aisle.DRINKS));
    }

    @Test
    void listsTheStoresOfAHouseholdOldestFirstWithoutTheRemovedOnes() {
        Store market = household();
        Store lidl = store(market.householdId(), "Lidl", NOW.plusSeconds(2), List.of(Aisle.DRINKS));
        Store corner = store(market.householdId(), "Épicerie", NOW.plusSeconds(1), List.of());
        Store foreign = household();

        assertThat(households.findStores(market.householdId())).containsExactly(market, corner, lidl);
        assertThat(households.findStore(market.householdId(), foreign.id())).isEmpty();
        households.rename(lidl.id(), "Lidl Gare");
        households.remove(corner.id(), NOW);
        entities.flush();
        entities.clear();

        assertThat(households.findStores(market.householdId()))
                .extracting(Store::name)
                .containsExactly("Marché", "Lidl Gare");
        assertThat(households.findStore(market.householdId(), corner.id())).isEmpty();
        assertThat(households.hasRemovedStore(market.householdId(), corner.id()))
                .isTrue();
        assertThat(households.hasRemovedStore(foreign.householdId(), corner.id()))
                .isFalse();
        assertThat(households.hasRemovedStore(market.householdId(), lidl.id())).isFalse();
    }

    @Test
    void findsAListByItselfOrByAnItemInItsHouseholdOnly() {
        Store market = household();
        Store foreign = household();
        Member alex = member(market.householdId());
        Article cider = article(market.householdId(), "Cidre");
        ShoppingList list = ShoppingList.open(market.id(), NOW);
        lists.save(list);
        ListItem item = ListItem.create(list.id(), cider.id(), 75, alex.id(), NOW);
        lists.save(item);

        assertThat(lists.findList(market.householdId(), list.id())).contains(list);
        assertThat(lists.findListOfItem(market.householdId(), item.id())).contains(list);
        assertThat(lists.findList(foreign.householdId(), list.id())).isEmpty();
        assertThat(lists.findListOfItem(foreign.householdId(), item.id())).isEmpty();
    }

    @Test
    void countsWhatIsStillToTakeOnTheActiveListOfEachStore() {
        Store market = household();
        Store lidl = store(market.householdId(), "Lidl", NOW.plusSeconds(1), List.of());
        Member alex = member(market.householdId());
        ShoppingList archived = ShoppingList.open(market.id(), NOW).finished(NOW, 0, 0, 0);
        lists.save(archived);
        ShoppingList active = ShoppingList.open(market.id(), NOW);
        lists.save(active);
        lists.save(ShoppingList.open(lidl.id(), NOW));
        ListItem cider = ListItem.create(
                active.id(), article(market.householdId(), "Cidre").id(), 75, alex.id(), NOW);
        lists.save(cider);
        lists.save(ListItem.create(
                        active.id(), article(market.householdId(), "Jus").id(), 75, alex.id(), NOW)
                .takenBy(alex.id(), NOW));
        lists.save(ListItem.create(
                archived.id(), article(market.householdId(), "Eau").id(), 75, alex.id(), NOW));

        assertThat(lists.countLeft(List.of(market.id(), lidl.id()))).containsExactly(Map.entry(market.id(), 1));
    }

    private Store store(UUID householdId, String name, Instant createdAt, List<Aisle> aisles) {
        Store store = new Store(UUID.randomUUID(), householdId, name, createdAt, aisles);
        households.save(store);
        return store;
    }

    private Store household() {
        Household household = new Household(UUID.randomUUID(), "Maison", NOW);
        households.save(household);
        Store store = new Store(UUID.randomUUID(), household.id(), "Marché", NOW, List.of(Aisle.FRESH, Aisle.BAKERY));
        households.save(store);
        return store;
    }

    private Member member(UUID householdId) {
        Member member = new Member(UUID.randomUUID(), "Alex", "Alex", householdId, null, NOW, NOW);
        members.save(member);
        return member;
    }

    private Article article(UUID householdId, String name) {
        Article article = new Article(UUID.randomUUID(), householdId, name, Aisle.DRINKS, Unit.VOLUME, null, 75, 0);
        articles.save(article);
        return article;
    }
}
