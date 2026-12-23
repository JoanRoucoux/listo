package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.RecipeEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipeJpaRepository extends JpaRepository<RecipeEntity, UUID> {

    List<RecipeEntity> findByHouseholdIdAndRemovedAtIsNull(UUID householdId);

    Optional<RecipeEntity> findByIdAndHouseholdIdAndRemovedAtIsNull(UUID id, UUID householdId);

    boolean existsByIdAndHouseholdIdAndRemovedAtNotNull(UUID id, UUID householdId);

    int countByHouseholdIdAndRemovedAtIsNull(UUID householdId);

    List<RecipeEntity> findByHouseholdIdAndIdIn(UUID householdId, Collection<UUID> ids);
}
