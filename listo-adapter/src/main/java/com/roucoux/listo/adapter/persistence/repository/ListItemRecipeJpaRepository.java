package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.ListItemRecipeEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ListItemRecipeJpaRepository extends JpaRepository<ListItemRecipeEntity, ListItemRecipeEntity.Key> {

    @Query("""
            select s from ListItemRecipeEntity s, ListItemEntity i
            where i.id = s.itemId and i.listId = :listId
            """)
    List<ListItemRecipeEntity> findOfList(@Param("listId") UUID listId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ListItemRecipeEntity s where s.itemId = :itemId and s.recipeId = :recipeId")
    void deleteOne(@Param("itemId") UUID itemId, @Param("recipeId") UUID recipeId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ListItemRecipeEntity s where s.itemId = :itemId")
    void deleteOfItem(@Param("itemId") UUID itemId);
}
