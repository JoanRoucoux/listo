package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.StoreEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreJpaRepository extends JpaRepository<StoreEntity, UUID> {

    List<StoreEntity> findByHouseholdIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(UUID householdId);

    Optional<StoreEntity> findByIdAndHouseholdIdAndRemovedAtIsNull(UUID id, UUID householdId);

    boolean existsByIdAndHouseholdIdAndRemovedAtNotNull(UUID id, UUID householdId);

    List<StoreEntity> findByHouseholdId(UUID householdId);
}
