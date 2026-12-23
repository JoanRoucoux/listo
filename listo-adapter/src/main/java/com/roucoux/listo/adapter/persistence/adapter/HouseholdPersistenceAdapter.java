package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.HouseholdEntity;
import com.roucoux.listo.adapter.persistence.entity.StoreAisleEntity;
import com.roucoux.listo.adapter.persistence.entity.StoreEntity;
import com.roucoux.listo.adapter.persistence.repository.HouseholdJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.StoreAisleJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.StoreJpaRepository;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
class HouseholdPersistenceAdapter implements HouseholdRepositoryPort {

    private final HouseholdJpaRepository households;
    private final StoreJpaRepository stores;
    private final StoreAisleJpaRepository aisles;

    HouseholdPersistenceAdapter(
            HouseholdJpaRepository households, StoreJpaRepository stores, StoreAisleJpaRepository aisles) {
        this.households = households;
        this.stores = stores;
        this.aisles = aisles;
    }

    @Override
    public Optional<Household> findHousehold(UUID id) {
        return households.findById(id).map(found -> new Household(found.id(), found.name(), found.createdAt()));
    }

    @Override
    public void lock(UUID householdId) {
        households.lockById(householdId).orElseThrow();
    }

    @Override
    public List<Store> findStores(UUID householdId) {
        return toStores(stores.findByHouseholdIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(householdId));
    }

    @Override
    public Optional<Store> findStore(UUID householdId, UUID storeId) {
        return stores.findByIdAndHouseholdIdAndRemovedAtIsNull(storeId, householdId)
                .map(found -> toStores(List.of(found)).getFirst());
    }

    @Override
    public boolean hasRemovedStore(UUID householdId, UUID storeId) {
        return stores.existsByIdAndHouseholdIdAndRemovedAtNotNull(storeId, householdId);
    }

    @Override
    public void rename(UUID storeId, String name) {
        stores.findById(storeId).orElseThrow().rename(name, ArticleName.fold(name));
    }

    @Override
    public void remove(UUID storeId, Instant removedAt) {
        stores.findById(storeId).orElseThrow().remove(removedAt);
    }

    @Override
    public void replaceAisles(UUID storeId, List<Aisle> order, Instant at) {
        stores.findById(storeId).orElseThrow().ordered(at);
        aisles.deleteAll(aisles.findByStoreIdOrderByPosition(storeId));
        aisles.flush();
        saveAisles(storeId, order);
    }

    @Override
    public void save(Household household) {
        households.save(new HouseholdEntity(household.id(), household.name(), household.createdAt()));
    }

    @Override
    public void save(Store store) {
        stores.save(new StoreEntity(
                store.id(), store.householdId(), store.name(), ArticleName.fold(store.name()), store.createdAt()));
        saveAisles(store.id(), store.aisles());
    }

    private void saveAisles(UUID storeId, List<Aisle> order) {
        aisles.saveAll(IntStream.range(0, order.size())
                .mapToObj(position ->
                        new StoreAisleEntity(storeId, order.get(position).code(), position))
                .toList());
    }

    private List<Store> toStores(List<StoreEntity> found) {
        Map<UUID, List<Aisle>> orders =
                aisles
                        .findByStoreIdInOrderByStoreIdAscPositionAsc(
                                found.stream().map(StoreEntity::id).toList())
                        .stream()
                        .collect(Collectors.groupingBy(
                                StoreAisleEntity::storeId,
                                Collectors.mapping(row -> Aisle.ofCode(row.aisle()), Collectors.toList())));
        return found.stream()
                .map(store -> new Store(
                        store.id(),
                        store.householdId(),
                        store.name(),
                        store.createdAt(),
                        orders.getOrDefault(store.id(), List.of())))
                .toList();
    }
}
