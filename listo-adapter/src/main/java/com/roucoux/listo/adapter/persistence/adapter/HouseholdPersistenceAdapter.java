package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.HouseholdEntity;
import com.roucoux.listo.adapter.persistence.entity.StoreAisleEntity;
import com.roucoux.listo.adapter.persistence.entity.StoreEntity;
import com.roucoux.listo.adapter.persistence.repository.HouseholdJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.StoreAisleJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.StoreJpaRepository;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
    public Optional<Store> findStoreOf(UUID householdId) {
        return stores.findFirstByHouseholdIdOrderByCreatedAt(householdId).map(this::toStore);
    }

    @Override
    public Optional<Store> lockStoreOf(UUID householdId) {
        return stores.lockByHouseholdId(householdId).map(this::toStore);
    }

    @Override
    public void replaceAisles(UUID storeId, List<Aisle> order) {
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
        stores.save(new StoreEntity(store.id(), store.householdId(), store.name(), store.createdAt()));
        saveAisles(store.id(), store.aisles());
    }

    private void saveAisles(UUID storeId, List<Aisle> order) {
        aisles.saveAll(IntStream.range(0, order.size())
                .mapToObj(position ->
                        new StoreAisleEntity(storeId, order.get(position).code(), position))
                .toList());
    }

    private Store toStore(StoreEntity found) {
        return new Store(
                found.id(),
                found.householdId(),
                found.name(),
                found.createdAt(),
                aisles.findByStoreIdOrderByPosition(found.id()).stream()
                        .map(row -> Aisle.ofCode(row.aisle()))
                        .toList());
    }
}
