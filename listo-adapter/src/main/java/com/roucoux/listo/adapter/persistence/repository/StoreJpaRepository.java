package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.StoreEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreJpaRepository extends JpaRepository<StoreEntity, UUID> {

    Optional<StoreEntity> findFirstByHouseholdIdOrderByCreatedAt(UUID householdId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StoreEntity s where s.householdId = :householdId order by s.createdAt limit 1")
    Optional<StoreEntity> lockByHouseholdId(@Param("householdId") UUID householdId);
}
