package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.InvalidNameException;
import com.roucoux.listo.domain.exception.business.LastStoreException;
import com.roucoux.listo.domain.exception.business.StoreExistsException;
import com.roucoux.listo.domain.exception.business.StoreLimitException;
import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Names;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.StoreOverview;
import com.roucoux.listo.domain.port.in.CreateStoreUseCase;
import com.roucoux.listo.domain.port.in.GetStoreUseCase;
import com.roucoux.listo.domain.port.in.ListStoresUseCase;
import com.roucoux.listo.domain.port.in.OrderAislesUseCase;
import com.roucoux.listo.domain.port.in.RemoveStoreUseCase;
import com.roucoux.listo.domain.port.in.RenameStoreUseCase;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class StoreService
        implements ListStoresUseCase,
                GetStoreUseCase,
                CreateStoreUseCase,
                RenameStoreUseCase,
                RemoveStoreUseCase,
                OrderAislesUseCase {

    private static final int MAX_STORES = 20;

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final ShoppingListRepositoryPort lists;
    private final ListRecipeRepositoryPort listRecipes;
    private final ListEventPort events;
    private final Clock clock;

    public StoreService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ShoppingListRepositoryPort lists,
            ListRecipeRepositoryPort listRecipes,
            ListEventPort events,
            Clock clock) {
        this.members = members;
        this.households = households;
        this.lists = lists;
        this.listRecipes = listRecipes;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public List<StoreOverview> stores(UUID memberId) {
        List<Store> stores = households.findStores(Memberships.householdOf(members, memberId));
        Map<UUID, Integer> left = lists.countLeft(stores.stream().map(Store::id).toList());
        return stores.stream()
                .map(store -> new StoreOverview(store, left.getOrDefault(store.id(), 0)))
                .toList();
    }

    @Override
    public Store store(UUID memberId, UUID storeId) {
        return Stores.target(households, Memberships.householdOf(members, memberId), storeId);
    }

    @Override
    public Store create(UUID memberId, String name, UUID copyFrom) {
        Member author = locked(memberId);
        String wanted = named(name);
        List<Store> stores = households.findStores(author.householdId());
        Store source = copyFrom == null
                ? stores.getFirst()
                : stores.stream()
                        .filter(store -> store.id().equals(copyFrom))
                        .findFirst()
                        .orElseThrow(StoreNotFoundException::new);
        if (stores.stream().anyMatch(store -> sameName(store, wanted))) {
            throw new StoreExistsException();
        }
        if (stores.size() >= MAX_STORES) {
            throw new StoreLimitException();
        }
        Store store = new Store(UUID.randomUUID(), author.householdId(), wanted, clock.instant(), source.aisles());
        households.save(store);
        ShoppingList list = ShoppingList.open(store.id(), store.createdAt());
        lists.save(list);
        announce(author, list);
        return store;
    }

    @Override
    public Store rename(UUID memberId, UUID storeId, String name) {
        Member author = locked(memberId);
        Store store = households.findStore(author.householdId(), storeId).orElseThrow(StoreNotFoundException::new);
        String wanted = named(name);
        if (store.name().equals(wanted)) {
            return store;
        }
        if (households.findStores(author.householdId()).stream()
                .anyMatch(other -> !other.id().equals(storeId) && sameName(other, wanted))) {
            throw new StoreExistsException();
        }
        households.rename(storeId, wanted);
        announce(author, lists.findActive(storeId));
        return new Store(store.id(), store.householdId(), wanted, store.createdAt(), store.aisles());
    }

    @Override
    public void remove(UUID memberId, UUID storeId) {
        Member author = locked(memberId);
        if (households.findStore(author.householdId(), storeId).isEmpty()) {
            if (households.hasRemovedStore(author.householdId(), storeId)) {
                return;
            }
            throw new StoreNotFoundException();
        }
        if (households.findStores(author.householdId()).size() == 1) {
            throw new LastStoreException();
        }
        households.remove(storeId, clock.instant());
        ShoppingList list = lists.findActive(storeId);
        announce(author, list);
        if (!ShareLowering.recipesOn(listRecipes, list.id()).isEmpty()) {
            events.publish(
                    new ListEvent(ListEvent.Type.MENU_CHANGED, author.householdId(), null, author, null, null, null));
        }
    }

    @Override
    public Store order(UUID memberId, UUID storeId, List<Aisle> aisles) {
        Member author = locked(memberId);
        Store store = Stores.target(households, author.householdId(), storeId);
        if (store.aisles().equals(aisles)) {
            return store;
        }
        households.replaceAisles(store.id(), aisles, clock.instant());
        ShoppingList list = lists.findActive(store.id());
        boolean anythingTaken = lists.findItems(list.id()).stream().anyMatch(ListItem::isTaken);
        ShoppingList changed = list.changed(anythingTaken, clock.instant());
        lists.save(changed);
        announce(author, changed);
        return new Store(store.id(), store.householdId(), store.name(), store.createdAt(), aisles);
    }

    private Member locked(UUID memberId) {
        Member author = Memberships.housedMember(members, memberId);
        households.lock(author.householdId());
        return author;
    }

    private void announce(Member author, ShoppingList list) {
        events.publish(
                new ListEvent(ListEvent.Type.STORE_CHANGED, author.householdId(), list, author, null, null, null));
    }

    private static String named(String raw) {
        String name = Names.normalize(raw);
        if (ArticleName.fold(name).isEmpty()) {
            throw new InvalidNameException();
        }
        return name;
    }

    private static boolean sameName(Store store, String name) {
        return ArticleName.fold(store.name()).equals(ArticleName.fold(name));
    }
}
