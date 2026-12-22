package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.StoreRestMapper;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.GetStoreUseCase;
import com.roucoux.listo.generated.api.StoreApi;
import com.roucoux.listo.generated.model.Store;
import com.roucoux.listo.generated.model.StoreAisles;
import com.roucoux.listo.infrastructure.transaction.HouseholdTransaction;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class StoreController implements StoreApi {

    private final FindMemberUseCase members;
    private final GetStoreUseCase stores;
    private final HouseholdTransaction households;
    private final StoreRestMapper mapper;

    StoreController(
            FindMemberUseCase members,
            GetStoreUseCase stores,
            HouseholdTransaction households,
            StoreRestMapper mapper) {
        this.households = households;
        this.members = members;
        this.stores = stores;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<Store> getStore() {
        return ResponseEntity.ok(
                mapper.toStore(stores.store(CurrentMember.of(members).id())));
    }

    @Override
    public ResponseEntity<Store> orderAisles(StoreAisles order) {
        if (order.getAisles().stream().anyMatch(Objects::isNull)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An aisle cannot be null");
        }
        return ResponseEntity.ok(
                mapper.toStore(households.order(CurrentMember.of(members).id(), mapper.toAisles(order.getAisles()))));
    }
}
