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

    @Query("""
            select count(r) > 0 from RecipeEntity r, RecipeIngredientEntity i
            where i.recipeId = r.id and r.householdId = :householdId and r.removedAt is null
                and i.articleId = :articleId
            """)
    boolean usesArticle(@Param("householdId") UUID householdId, @Param("articleId") UUID articleId);

    @Query("select r.id from RecipeEntity r where r.householdId = :householdId and r.mutationId = :mutationId")
    Optional<UUID> findIdCreatedBy(@Param("householdId") UUID householdId, @Param("mutationId") UUID mutationId);

    @Modifying(flushAutomatically = true)
    @Query("update RecipeEntity r set r.mutationId = :mutationId where r.id = :id")
    void markCreatedBy(@Param("id") UUID id, @Param("mutationId") UUID mutationId);

    @Modifying(flushAutomatically = true)
    @Query("update RecipeEntity r set r.sourcedAt = :sourcedAt where r.id = :id and r.sourcedAt is null")
    void markSourced(@Param("id") UUID id, @Param("sourcedAt") Instant sourcedAt);
}
