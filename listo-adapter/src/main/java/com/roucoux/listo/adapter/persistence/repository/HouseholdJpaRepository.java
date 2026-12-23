package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.HouseholdEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HouseholdJpaRepository extends JpaRepository<HouseholdEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HouseholdEntity h where h.id = :id")
    Optional<HouseholdEntity> lockById(@Param("id") UUID id);
}
