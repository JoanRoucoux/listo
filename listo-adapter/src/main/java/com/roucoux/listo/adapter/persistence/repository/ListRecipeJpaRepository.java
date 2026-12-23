package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.ListRecipeEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ListRecipeJpaRepository extends JpaRepository<ListRecipeEntity, ListRecipeEntity.Key> {

    record Named(UUID recipeId, String name, int servings, Instant addedAt) {}

    @Query("""
            select new com.roucoux.listo.adapter.persistence.repository.ListRecipeJpaRepository$Named(
                l.recipeId, r.name, l.servings, l.addedAt)
            from ListRecipeEntity l, RecipeEntity r
            where r.id = l.recipeId and r.removedAt is null and l.listId = :listId
            order by l.addedAt, l.recipeId
            """)
    List<Named> findNamed(@Param("listId") UUID listId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ListRecipeEntity l where l.listId = :listId and l.recipeId = :recipeId")
    void deleteOne(@Param("listId") UUID listId, @Param("recipeId") UUID recipeId);
}
