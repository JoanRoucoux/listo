package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.AppliedMutationEntity;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppliedMutationJpaRepository extends JpaRepository<AppliedMutationEntity, AppliedMutationEntity.Key> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from AppliedMutationEntity m where m.householdId = :householdId and m.appliedAt < :limit")
    void deleteBefore(@Param("householdId") UUID householdId, @Param("limit") Instant limit);
}
