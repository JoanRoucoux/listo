package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.StoreOverview;
import com.roucoux.listo.domain.port.in.CreateStoreUseCase;
import com.roucoux.listo.domain.port.in.GetStoreUseCase;
import com.roucoux.listo.domain.port.in.ListStoresUseCase;
import com.roucoux.listo.domain.port.in.OrderAislesUseCase;
import com.roucoux.listo.domain.port.in.RemoveStoreUseCase;
import com.roucoux.listo.domain.port.in.RenameStoreUseCase;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class StoreTransaction {

    private final ListStoresUseCase listing;
    private final GetStoreUseCase reading;
    private final CreateStoreUseCase creating;
    private final RenameStoreUseCase renaming;
    private final RemoveStoreUseCase removing;
    private final OrderAislesUseCase ordering;

    StoreTransaction(
            ListStoresUseCase listing,
            GetStoreUseCase reading,
            CreateStoreUseCase creating,
            RenameStoreUseCase renaming,
            RemoveStoreUseCase removing,
            OrderAislesUseCase ordering) {
        this.listing = listing;
        this.reading = reading;
        this.creating = creating;
        this.renaming = renaming;
        this.removing = removing;
        this.ordering = ordering;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<StoreOverview> stores(UUID memberId) {
        return listing.stores(memberId);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Store store(UUID memberId, UUID storeId) {
        return reading.store(memberId, storeId);
    }

    @Transactional
    public Store create(UUID memberId, String name, UUID copyFrom) {
        return creating.create(memberId, name, copyFrom);
    }

    @Transactional
    public Store rename(UUID memberId, UUID storeId, String name) {
        return renaming.rename(memberId, storeId, name);
    }

    @Transactional
    public void remove(UUID memberId, UUID storeId) {
        removing.remove(memberId, storeId);
    }

    @Transactional
    public Store order(UUID memberId, UUID storeId, List<Aisle> aisles) {
        return ordering.order(memberId, storeId, aisles);
    }
}
