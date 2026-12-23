package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.ShoppingListEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShoppingListJpaRepository extends JpaRepository<ShoppingListEntity, UUID> {

    record Left(UUID storeId, long items) {}

    record Timed(Instant startedAt, Instant finishedAt) {}

    record Finished(Instant startedAt, Instant finishedAt, Integer carriedAgain, long taken, long takers) {}

    @Query("""
            select new com.roucoux.listo.adapter.persistence.repository.ShoppingListJpaRepository$Finished(
                l.startedAt, l.finishedAt, l.carriedAgain, count(i), count(distinct i.takenBy))
            from ShoppingListEntity l
                join StoreEntity s on s.id = l.storeId
                left join ListItemEntity i on i.listId = l.id and i.takenAt is not null
            where s.householdId = :householdId and l.finishedAt is not null
            group by l.id, l.startedAt, l.finishedAt, l.carriedAgain
            """)
    List<Finished> findFinishedOfHousehold(@Param("householdId") UUID householdId);

    List<ShoppingListEntity> findByStoreIdAndFinishedAtNotNullOrderByFinishedAtDescIdDesc(UUID storeId, Limit limit);

    @Query("""
            select new com.roucoux.listo.adapter.persistence.repository.ShoppingListJpaRepository$Timed(
                l.startedAt, l.finishedAt)
            from ShoppingListEntity l, StoreEntity s
            where s.id = l.storeId and s.householdId = :householdId
                and l.startedAt is not null and l.finishedAt is not null
                and (select count(i) from ListItemEntity i where i.listId = l.id and i.takenAt is not null)
                    >= :minimumTaken
            """)
    List<Timed> findTimed(@Param("householdId") UUID householdId, @Param("minimumTaken") long minimumTaken);

    Optional<ShoppingListEntity> findByStoreIdAndFinishedAtIsNull(UUID storeId);

    @Query("""
            select l from ShoppingListEntity l, StoreEntity s
            where s.id = l.storeId and s.householdId = :householdId and l.id = :listId
            """)
    Optional<ShoppingListEntity> findOfHousehold(@Param("householdId") UUID householdId, @Param("listId") UUID listId);

    @Query("""
            select l from ShoppingListEntity l, StoreEntity s, ListItemEntity i
            where s.id = l.storeId and s.householdId = :householdId and i.listId = l.id and i.id = :itemId
            """)
    Optional<ShoppingListEntity> findHolding(@Param("householdId") UUID householdId, @Param("itemId") UUID itemId);

    @Query("""
            select count(l) > 0 from ShoppingListEntity l, StoreEntity s
            where s.id = l.storeId and s.householdId = :householdId and l.finishedAt is not null
            """)
    boolean hasFinished(@Param("householdId") UUID householdId);

    @Query("""
            select l from ShoppingListEntity l, StoreEntity s
            where s.id = l.storeId and s.householdId = :householdId and l.finishedAt is null
                and exists (
                    select 1 from ListItemEntity i, ListItemRecipeEntity r
                    where i.listId = l.id and r.itemId = i.id and r.recipeId = :recipeId)
            """)
    List<ShoppingListEntity> findActiveWith(@Param("householdId") UUID householdId, @Param("recipeId") UUID recipeId);

    @Query("""
            select l from ShoppingListEntity l, StoreEntity s
            where s.id = l.storeId and s.householdId = :householdId and s.removedAt is null and l.finishedAt is null
                and exists (
                    select 1 from ListItemEntity i where i.listId = l.id and i.articleId = :articleId)
            """)
    List<ShoppingListEntity> findActiveShowing(
            @Param("householdId") UUID householdId, @Param("articleId") UUID articleId);

    @Query("""
            select new com.roucoux.listo.adapter.persistence.repository.ShoppingListJpaRepository$Left(
                l.storeId, count(i))
            from ShoppingListEntity l, ListItemEntity i
            where i.listId = l.id and l.storeId in :storeIds and l.finishedAt is null and i.takenAt is null
            group by l.storeId
            """)
    List<Left> countLeft(@Param("storeIds") Collection<UUID> storeIds);
}
