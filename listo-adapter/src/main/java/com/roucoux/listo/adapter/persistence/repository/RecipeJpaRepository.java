package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.RecipeEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecipeJpaRepository extends JpaRepository<RecipeEntity, UUID> {

    List<RecipeEntity> findByHouseholdIdAndRemovedAtIsNull(UUID householdId);

    Optional<RecipeEntity> findByIdAndHouseholdIdAndRemovedAtIsNull(UUID id, UUID householdId);

    boolean existsByIdAndHouseholdIdAndRemovedAtNotNull(UUID id, UUID householdId);

    int countByHouseholdIdAndRemovedAtIsNull(UUID householdId);

    List<RecipeEntity> findByHouseholdIdAndIdIn(UUID householdId, Collection<UUID> ids);

    List<RecipeEntity> findByHouseholdId(UUID householdId);

    @Modifying(flushAutomatically = true)
    @Query("update RecipeEntity r set r.sourcedAt = :sourcedAt where r.id = :id and r.sourcedAt is null")
    void markSourced(@Param("id") UUID id, @Param("sourcedAt") Instant sourcedAt);
}
