package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.ListItemEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ListItemJpaRepository extends JpaRepository<ListItemEntity, UUID> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ListItemEntity i set i.unit = :unit, i.packWord = :packWord
            where i.articleId = :articleId and i.unit is null and i.listId in (
                select l.id from ShoppingListEntity l, StoreEntity s
                where s.id = l.storeId and s.householdId = :householdId and l.finishedAt is not null)
            """)
    void keepCountingOfFinished(
            @Param("householdId") UUID householdId,
            @Param("articleId") UUID articleId,
            @Param("unit") String unit,
            @Param("packWord") String packWord);

    List<ListItemEntity> findByListIdOrderByAddedAtAscIdAsc(UUID listId);

    List<ListItemEntity> findByListIdInAndTakenAtNotNullOrderByAddedAtAscIdAsc(Collection<UUID> listIds);
}
