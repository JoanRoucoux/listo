package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Store;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HouseholdRepositoryPort {

    Optional<Household> findHousehold(UUID id);

    void lock(UUID householdId);

    List<Store> findStores(UUID householdId);

    Optional<Store> findStore(UUID householdId, UUID storeId);

    boolean hasRemovedStore(UUID householdId, UUID storeId);

    void rename(UUID storeId, String name);

    void remove(UUID storeId, Instant removedAt);

    void replaceAisles(UUID storeId, List<Aisle> aisles, Instant at);

    void save(Household household);

    void save(Store store);
}
