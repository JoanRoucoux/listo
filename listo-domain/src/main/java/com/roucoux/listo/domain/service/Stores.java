package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import java.util.UUID;

final class Stores {

    private Stores() {}

    static Store target(HouseholdRepositoryPort households, UUID householdId, UUID storeId) {
        if (storeId == null) {
            return households.findStores(householdId).getFirst();
        }
        return households.findStore(householdId, storeId).orElseThrow(StoreNotFoundException::new);
    }
}
