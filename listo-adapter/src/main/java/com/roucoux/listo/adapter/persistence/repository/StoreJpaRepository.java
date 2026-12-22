package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.StoreEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreJpaRepository extends JpaRepository<StoreEntity, UUID> {

    Optional<StoreEntity> findFirstByHouseholdIdOrderByCreatedAt(UUID householdId);
}
