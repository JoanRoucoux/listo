package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.StoreRestMapper;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.generated.api.StoreApi;
import com.roucoux.listo.generated.model.Store;
import com.roucoux.listo.generated.model.StoreAisles;
import com.roucoux.listo.generated.model.StoreCreation;
import com.roucoux.listo.generated.model.StoreName;
import com.roucoux.listo.generated.model.StoreOverview;
import com.roucoux.listo.infrastructure.transaction.StoreTransaction;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StoreController implements StoreApi {

    private final FindMemberUseCase members;
    private final StoreTransaction stores;
    private final StoreRestMapper mapper;

    StoreController(FindMemberUseCase members, StoreTransaction stores, StoreRestMapper mapper) {
        this.members = members;
        this.stores = stores;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<List<StoreOverview>> listStores() {
        return ResponseEntity.ok(mapper.toOverviews(stores.stores(memberId())));
    }

    @Override
    public ResponseEntity<Store> createStore(StoreCreation creation) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toStore(stores.create(memberId(), creation.getName(), creation.getCopyFrom())));
    }

    @Override
    public ResponseEntity<Store> renameStore(UUID storeId, StoreName name) {
        return ResponseEntity.ok(mapper.toStore(stores.rename(memberId(), storeId, name.getName())));
    }

    @Override
    public ResponseEntity<Void> removeStore(UUID storeId) {
        stores.remove(memberId(), storeId);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Store> getStore(UUID storeId) {
        return ResponseEntity.ok(mapper.toStore(stores.store(memberId(), storeId)));
    }

    @Override
    public ResponseEntity<Store> orderAisles(StoreAisles order, UUID storeId) {
        return ResponseEntity.ok(mapper.toStore(
                stores.order(memberId(), storeId, mapper.toAisles(Bodies.withoutNull(order.getAisles())))));
    }

    private UUID memberId() {
        return CurrentMember.of(members).id();
    }
}
