package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.StoreRestMapper;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.GetStoreUseCase;
import com.roucoux.listo.generated.api.StoreApi;
import com.roucoux.listo.generated.model.Store;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StoreController implements StoreApi {

    private final FindMemberUseCase members;
    private final GetStoreUseCase stores;
    private final StoreRestMapper mapper;

    StoreController(FindMemberUseCase members, GetStoreUseCase stores, StoreRestMapper mapper) {
        this.members = members;
        this.stores = stores;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<Store> getStore() {
        return ResponseEntity.ok(
                mapper.toStore(stores.store(CurrentMember.of(members).id())));
    }
}
