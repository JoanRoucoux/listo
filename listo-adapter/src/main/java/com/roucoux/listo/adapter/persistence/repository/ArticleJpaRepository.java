package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.ArticleEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleJpaRepository extends JpaRepository<ArticleEntity, UUID> {

    List<ArticleEntity> findByHouseholdIdAndRemovedAtIsNullOrderByUsesDescFoldedNameAsc(UUID householdId);

    List<ArticleEntity> findByHouseholdIdAndIdIn(UUID householdId, Collection<UUID> ids);

    Optional<ArticleEntity> findByHouseholdIdAndId(UUID householdId, UUID id);

    List<ArticleEntity> findByHouseholdIdAndIdInAndRemovedAtIsNull(UUID householdId, Collection<UUID> ids);

    Optional<ArticleEntity> findByHouseholdIdAndFoldedNameAndRemovedAtIsNull(UUID householdId, String foldedName);

    boolean existsByHouseholdIdAndFoldedNameAndRemovedAtIsNull(UUID householdId, String foldedName);

    Optional<ArticleEntity> findFirstByHouseholdIdAndFoldedNameAndUnitAndRemovedAtNotNullOrderByRemovedAtDesc(
            UUID householdId, String foldedName, String unit);

    @Modifying(flushAutomatically = true)
    @Query("update ArticleEntity a set a.removedAt = :removedAt where a.id = :id")
    void markRemoved(@Param("id") UUID id, @Param("removedAt") Instant removedAt);

    @Modifying(flushAutomatically = true)
    @Query("update ArticleEntity a set a.removedAt = null where a.id = :id")
    void markKept(@Param("id") UUID id);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            insert into article
                (id, household_id, name, folded_name, aisle, unit, pack_word, usual_quantity, uses)
            select gen_random_uuid(), :householdId, name, folded_name, aisle, unit, pack_word, usual_quantity, uses
            from starter_article
            """, nativeQuery = true)
    void copyStarterCatalogue(@Param("householdId") UUID householdId);
}
