package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.InvalidNameException;
import com.roucoux.listo.domain.exception.business.ItemNotFoundException;
import com.roucoux.listo.domain.exception.business.LastStoreException;
import com.roucoux.listo.domain.exception.business.StoreExistsException;
import com.roucoux.listo.domain.exception.business.StoreLimitException;
import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.StoreOverview;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoreServiceTest {

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();
    private final UUID first = world.stores.stores(alex).getFirst().store().id();

    private Store create(String name) {
        world.store.clock.advance(Duration.ofMinutes(1));
        return world.stores.create(alex, name, null);
    }

    private UUID milk() {
        return world.catalogue.articles(alex).getFirst().id();
    }

    private ItemChange addMilk(UUID storeId) {
        return world.lists.add(alex, storeId, UUID.randomUUID(), milk(), 1);
    }

    private List<String> names() {
        return world.stores.stores(alex).stream()
                .map(overview -> overview.store().name())
                .toList();
    }

    private UUID neighbourStore() {
        Store foreign = new Store(
                UUID.randomUUID(), UUID.randomUUID(), "Halles", world.store.clock.instant(), List.of(Aisle.DRINKS));
        world.store.save(foreign);
        return foreign.id();
    }

    @Test
    void opensAStoreWithTheAislesOfTheOldestOneAndAnEmptyList() {
        world.store.events.clear();

        Store lidl = create("  Lidl ");

        assertThat(lidl.name()).isEqualTo("Lidl");
        assertThat(lidl.aisles()).containsExactly(Aisle.FRESH, Aisle.BAKERY);
        assertThat(names()).containsExactly("Marché", "Lidl");
        ListContent list = world.lists.list(alex, lidl.id());
        assertThat(list.lines()).isEmpty();
        assertThat(list.list().revision()).isZero();
        assertThat(world.store.events).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(ListEvent.Type.STORE_CHANGED);
            assertThat(event.list()).isEqualTo(list.list());
        });
    }

    @Test
    void copiesTheAislesOfTheStoreAsked() {
        Store lidl = create("Lidl");
        world.stores.order(alex, lidl.id(), List.of(Aisle.DRINKS));

        assertThat(world.stores.create(alex, "Monoprix", lidl.id()).aisles()).containsExactly(Aisle.DRINKS);
        assertThat(world.stores.store(alex, null).aisles()).containsExactly(Aisle.FRESH, Aisle.BAKERY);
        assertThatThrownBy(() -> world.stores.create(alex, "Carrefour", neighbourStore()))
                .isInstanceOf(StoreNotFoundException.class);
    }

    @Test
    void refusesANameTheHouseholdHasWhateverItsCaseAndAccents() {
        assertThatThrownBy(() -> create("MARCHE")).isInstanceOf(StoreExistsException.class);
        assertThatThrownBy(() -> create("\u0301")).isInstanceOf(InvalidNameException.class);
        assertThat(names()).containsExactly("Marché");
    }

    @Test
    void holdsTwentyStoresAtMost() {
        for (int number = 2; number <= 20; number++) {
            create("Magasin " + number);
        }

        assertThatThrownBy(() -> create("De trop")).isInstanceOf(StoreLimitException.class);

        world.stores.remove(alex, first);
        assertThat(create("De trop").name()).isEqualTo("De trop");
    }

    @Test
    void renamesAStoreAndTellsOnceUnlessNothingChanges() {
        world.store.events.clear();

        world.stores.rename(alex, first, " Marché ");
        assertThat(world.store.events).isEmpty();

        assertThat(world.stores.rename(alex, first, "MARCHE").name()).isEqualTo("MARCHE");
        assertThat(names()).containsExactly("MARCHE");
        assertThat(world.store.events).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(ListEvent.Type.STORE_CHANGED);
            assertThat(event.list().storeId()).isEqualTo(first);
            assertThat(event.list().revision()).isZero();
        });
    }

    @Test
    void refusesToRenameIntoAnotherStoreOrOneThatIsNotThere() {
        Store lidl = create("Lidl");

        assertThatThrownBy(() -> world.stores.rename(alex, lidl.id(), "marche"))
                .isInstanceOf(StoreExistsException.class);
        assertThatThrownBy(() -> world.stores.rename(alex, neighbourStore(), "Autre"))
                .isInstanceOf(StoreNotFoundException.class);
        world.stores.remove(alex, lidl.id());
        assertThatThrownBy(() -> world.stores.rename(alex, lidl.id(), "Autre"))
                .isInstanceOf(StoreNotFoundException.class);
    }

    @Test
    void removesAStoreOnceAndKeepsItsList() {
        Store lidl = create("Lidl");
        UUID item = addMilk(lidl.id()).line().item().id();
        UUID list = world.lists.list(alex, lidl.id()).list().id();
        world.store.events.clear();

        world.stores.remove(alex, lidl.id());
        world.stores.remove(alex, lidl.id());

        assertThat(names()).containsExactly("Marché");
        assertThat(world.store.lists).containsKey(list);
        assertThat(world.store.items).containsKey(item);
        assertThat(world.store.events).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(ListEvent.Type.STORE_CHANGED);
            assertThat(event.list().id()).isEqualTo(list);
        });
    }

    @Test
    void keepsTheOnlyStore() {
        assertThatThrownBy(() -> world.stores.remove(alex, first)).isInstanceOf(LastStoreException.class);
        assertThatThrownBy(() -> world.stores.remove(alex, neighbourStore()))
                .isInstanceOf(StoreNotFoundException.class);
        assertThatThrownBy(() -> world.stores.remove(alex, UUID.randomUUID()))
                .isInstanceOf(StoreNotFoundException.class);
        Store lidl = create("Lidl");
        world.stores.remove(alex, lidl.id());

        world.stores.remove(alex, lidl.id());

        assertThat(names()).containsExactly("Marché");
    }

    @Test
    void countsWhatIsStillToTakeInEachStore() {
        Store lidl = create("Lidl");
        UUID item = addMilk(null).line().item().id();
        addMilk(lidl.id());
        world.lists.take(alex, item, true);

        assertThat(world.stores.stores(alex)).extracting(StoreOverview::left).containsExactly(0, 1);
    }

    @Test
    void worksOnTheOldestStoreLeftWhenNoneIsNamed() {
        Store lidl = create("Lidl");
        addMilk(lidl.id());

        world.stores.remove(alex, first);

        assertThat(world.lists.list(alex, null).lines()).hasSize(1);
        assertThat(world.stores.store(alex, null).id()).isEqualTo(lidl.id());
    }

    @Test
    void answersTheSameForARemovedStoreAndAForeignOne() {
        Store lidl = create("Lidl");
        world.stores.remove(alex, lidl.id());

        for (UUID store : List.of(lidl.id(), neighbourStore())) {
            assertThatThrownBy(() -> world.stores.store(alex, store)).isInstanceOf(StoreNotFoundException.class);
            assertThatThrownBy(() -> world.stores.order(alex, store, List.of(Aisle.FRESH)))
                    .isInstanceOf(StoreNotFoundException.class);
            assertThatThrownBy(() -> world.lists.list(alex, store)).isInstanceOf(StoreNotFoundException.class);
            assertThatThrownBy(() -> addMilk(store)).isInstanceOf(StoreNotFoundException.class);
        }
    }

    @Test
    void findsAnItemAndACompletionThroughTheirOwnList() {
        Store lidl = create("Lidl");
        UUID item = addMilk(lidl.id()).line().item().id();
        UUID list = world.lists.list(alex, lidl.id()).list().id();

        assertThat(world.lists.change(alex, item, 4).list().id()).isEqualTo(list);
        assertThat(world.lists.take(alex, item, true).list().id()).isEqualTo(list);

        ListContent next = world.lists.finish(alex, list, Set.of());
        assertThat(next.list().storeId()).isEqualTo(lidl.id());
        assertThat(world.lists.finish(alex, list, Set.of()).list()).isEqualTo(next.list());
        assertThat(world.lists.remove(alex, item).list().storeId()).isEqualTo(lidl.id());
    }

    @Test
    void leavesTheListOfARemovedStoreAsItWas() {
        Store lidl = create("Lidl");
        UUID item = addMilk(lidl.id()).line().item().id();
        UUID list = world.lists.list(alex, lidl.id()).list().id();
        world.stores.remove(alex, lidl.id());

        assertThatThrownBy(() -> world.lists.change(alex, item, 4)).isInstanceOf(ItemNotFoundException.class);
        assertThatThrownBy(() -> world.lists.take(alex, item, true)).isInstanceOf(ItemNotFoundException.class);
        assertThat(world.lists.remove(alex, item).list().storeId()).isEqualTo(first);
        assertThatThrownBy(() -> world.lists.finish(alex, list, Set.of())).isInstanceOf(StoreNotFoundException.class);
        assertThat(world.store.items).containsKey(item);
        assertThat(world.store.lists.get(list).finishedAt()).isNull();
    }

    @Test
    void finishesNothingForAListThatIsUnknownOrForeign() {
        UUID foreignList = UUID.randomUUID();
        world.store.save(new ShoppingList(
                foreignList, neighbourStore(), 0, world.store.clock.instant(), null, null, null, null, null));
        UUID own = world.lists.list(alex, null).list().id();

        for (UUID list : List.of(foreignList, UUID.randomUUID())) {
            assertThatThrownBy(() -> world.lists.finish(alex, list, Set.of()))
                    .isInstanceOf(StoreNotFoundException.class);
        }
        assertThat(world.lists.list(alex, null).list().id()).isEqualTo(own);
        assertThat(world.store.lists.get(foreignList).finishedAt()).isNull();
    }

    @Test
    void callsAListFirstOnlyWhileNoStoreEverFinishedOne() {
        Store lidl = create("Lidl");
        world.lists.finish(alex, world.lists.list(alex, lidl.id()).list().id(), Set.of());
        world.stores.remove(alex, lidl.id());

        assertThat(world.lists.list(alex, null).first()).isFalse();
    }

    @Test
    void locksTheHouseholdForEveryWriteToStoresAislesAndLists() {
        Store lidl = create("Lidl");
        world.store.locks.clear();

        world.stores.order(alex, lidl.id(), List.of(Aisle.DRINKS));
        world.stores.rename(alex, lidl.id(), "Lidl gare");
        UUID item = addMilk(lidl.id()).line().item().id();
        world.lists.change(alex, item, 2);
        world.lists.take(alex, item, true);
        world.lists.remove(alex, item);
        world.lists.finish(alex, world.lists.list(alex, lidl.id()).list().id(), Set.of());
        world.stores.remove(alex, lidl.id());
        world.stores.create(alex, "Monoprix", null);

        assertThat(world.store.locks).hasSize(9);
    }

    @Test
    void refusesAMemberWithoutHousehold() {
        Scenario empty = new Scenario();
        UUID lonely = empty.founder("Alex").member().id();

        assertThatThrownBy(() -> empty.stores.stores(lonely)).isInstanceOf(HouseholdMissingException.class);
        assertThatThrownBy(() -> empty.stores.create(lonely, "Lidl", null))
                .isInstanceOf(HouseholdMissingException.class);
        assertThatThrownBy(() -> empty.stores.remove(lonely, UUID.randomUUID()))
                .isInstanceOf(HouseholdMissingException.class);
    }
}
