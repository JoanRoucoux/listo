package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Store;
import java.util.Optional;
import java.util.UUID;

public interface HouseholdRepositoryPort {

    Optional<Household> findHousehold(UUID id);

    Optional<Store> findStoreOf(UUID householdId);

    void save(Household household);

    void save(Store store);
}
