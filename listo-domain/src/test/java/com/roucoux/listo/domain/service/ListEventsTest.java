package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.ShoppingList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListEventsTest {

    private final Scenario world = new Scenario();
    private final Member alex = world.founderWithHousehold("Alex").member();
    private final UUID alexId = alex.id();
    private final UUID household = world.store.findById(alexId).orElseThrow().householdId();

    private UUID milk() {
        return world.catalogue.articles(alexId).getFirst().id();
    }

    private ItemChange addMilk(int quantity) {
        return world.lists.add(alexId, null, UUID.randomUUID(), milk(), quantity);
    }

    private UUID milkOnTheList() {
        UUID item = addMilk(1).line().item().id();
        world.store.events.clear();
        return item;
    }

    private ListEvent onlyEvent() {
        assertThat(world.store.events).hasSize(1);
        ListEvent event = world.store.events.getFirst();
        world.store.events.clear();
        assertThat(event.householdId()).isEqualTo(household);
        assertThat(event.author().id()).isEqualTo(alexId);
        return event;
    }

    @Test
    void announcesAnAdditionWithItsMutation() {
        UUID mutation = UUID.randomUUID();

        ItemChange change = world.lists.add(alexId, null, mutation, milk(), 2);

        ListEvent event = onlyEvent();
        assertThat(event.type()).isEqualTo(ListEvent.Type.ITEM_ADDED);
        assertThat(event.list()).isEqualTo(change.list());
        assertThat(event.line()).isEqualTo(change.line());
        assertThat(event.mutationId()).isEqualTo(mutation);
        assertThat(event.itemId()).isNull();
    }

    @Test
    void announcesNothingForARepeatedAddition() {
        UUID mutation = UUID.randomUUID();
        world.lists.add(alexId, null, mutation, milk(), 2);
        world.store.events.clear();

        world.lists.add(alexId, null, mutation, milk(), 2);

        assertThat(world.store.events).isEmpty();
    }

    @Test
    void announcesNothingWhenAnAdditionLeavesTheLineAsItWas() {
        addMilk(ListItem.MAX_QUANTITY);
        world.store.events.clear();

        addMilk(1);

        assertThat(world.store.events).isEmpty();
    }

    @Test
    void announcesATakenItemAsSuch() {
        UUID item = milkOnTheList();

        ItemChange change = world.lists.take(alexId, item, true);

        ListEvent event = onlyEvent();
        assertThat(event.type()).isEqualTo(ListEvent.Type.ITEM_TAKEN);
        assertThat(event.list()).isEqualTo(change.list());
        assertThat(event.line()).isEqualTo(change.line());
        assertThat(event.mutationId()).isNull();
        assertThat(event.itemId()).isNull();
    }

    @Test
    void announcesAPutBackAndAQuantityAsChanges() {
        UUID item = milkOnTheList();
        world.lists.take(alexId, item, true);
        world.store.events.clear();

        world.lists.take(alexId, item, false);
        assertThat(onlyEvent().type()).isEqualTo(ListEvent.Type.ITEM_CHANGED);

        ItemChange change = world.lists.change(alexId, item, 5);
        ListEvent event = onlyEvent();
        assertThat(event.type()).isEqualTo(ListEvent.Type.ITEM_CHANGED);
        assertThat(event.line()).isEqualTo(change.line());
    }

    @Test
    void announcesNothingWhenAnItemStaysAsItIs() {
        UUID item = milkOnTheList();

        world.lists.take(alexId, item, false);
        world.lists.change(alexId, item, 1);

        assertThat(world.store.events).isEmpty();
    }

    @Test
    void announcesARemovalOnce() {
        UUID item = milkOnTheList();

        ItemChange change = world.lists.remove(alexId, item);

        ListEvent event = onlyEvent();
        assertThat(event.type()).isEqualTo(ListEvent.Type.ITEM_REMOVED);
        assertThat(event.list()).isEqualTo(change.list());
        assertThat(event.itemId()).isEqualTo(item);
        assertThat(event.line()).isNull();

        world.lists.remove(alexId, item);
        assertThat(world.store.events).isEmpty();
    }

    @Test
    void announcesTheArchivedListOnceWithItsNextRevision() {
        milkOnTheList();
        ShoppingList before = world.lists.list(alexId, null).list();

        world.lists.finish(alexId, before.id(), Set.of());

        ListEvent event = onlyEvent();
        assertThat(event.type()).isEqualTo(ListEvent.Type.LIST_FINISHED);
        assertThat(event.list().id()).isEqualTo(before.id());
        assertThat(event.list().revision()).isEqualTo(before.revision() + 1);
        assertThat(event.list().finishedAt()).isNotNull();
        assertThat(event.line()).isNull();
        assertThat(event.itemId()).isNull();

        world.lists.finish(alexId, before.id(), Set.of());
        assertThat(world.store.events).isEmpty();
    }

    @Test
    void announcesANewOrderOfTheAislesOnce() {
        world.stores.order(alexId, null, List.of(Aisle.DRINKS, Aisle.FRESH));

        ListEvent event = onlyEvent();
        assertThat(event.type()).isEqualTo(ListEvent.Type.STORE_CHANGED);
        assertThat(event.list()).isEqualTo(world.lists.list(alexId, null).list());
        assertThat(event.line()).isNull();

        world.stores.order(alexId, null, List.of(Aisle.DRINKS, Aisle.FRESH));
        assertThat(world.store.events).isEmpty();
    }

    @Test
    void announcesAnItemAddedAgainAfterItWasTaken() {
        UUID item = milkOnTheList();
        world.lists.take(alexId, item, true);
        world.store.events.clear();

        addMilk(3);

        assertThat(onlyEvent().type()).isEqualTo(ListEvent.Type.ITEM_ADDED);
    }

    @Test
    void namesTheMemberWhoActed() {
        IssuedInvitation invitation = world.household.invite(alexId);
        Member sam = world.enrolment.start(invitation.token().value(), "Sam");
        world.store.addPasskey("Sam", "key-sam");
        world.enrolment.complete(sam.id(), null, "key-sam");
        UUID item = milkOnTheList();

        world.lists.take(sam.id(), item, true);

        assertThat(world.store.events)
                .singleElement()
                .satisfies(event -> assertThat(event.author().firstName()).isEqualTo("Sam"));
    }
}
