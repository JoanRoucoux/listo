package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.StoreAisleEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreAisleJpaRepository extends JpaRepository<StoreAisleEntity, StoreAisleEntity.Key> {

    List<StoreAisleEntity> findByStoreIdOrderByPosition(UUID storeId);

    List<StoreAisleEntity> findByStoreIdInOrderByStoreIdAscPositionAsc(Collection<UUID> storeIds);
}
