package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.CookingEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CookingJpaRepository extends JpaRepository<CookingEntity, UUID> {

    record Count(UUID recipeId, long times, Instant last) {}

    boolean existsByHouseholdIdAndMutationId(UUID householdId, UUID mutationId);

    @Query("""
            select new com.roucoux.listo.adapter.persistence.repository.CookingJpaRepository$Count(
                c.recipeId, count(c), max(c.cookedAt))
            from CookingEntity c
            where c.recipeId in :recipeIds
            group by c.recipeId
            """)
    List<Count> countOf(@Param("recipeIds") Collection<UUID> recipeIds);

    List<CookingEntity> findByHouseholdId(UUID householdId);
}
