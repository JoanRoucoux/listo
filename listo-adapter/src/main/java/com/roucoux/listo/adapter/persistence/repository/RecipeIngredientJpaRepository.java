package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.RecipeIngredientEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecipeIngredientJpaRepository
        extends JpaRepository<RecipeIngredientEntity, RecipeIngredientEntity.Key> {

    List<RecipeIngredientEntity> findByRecipeIdInOrderByRecipeIdAscPositionAsc(Collection<UUID> recipeIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RecipeIngredientEntity r where r.recipeId = :recipeId")
    void deleteOfRecipe(@Param("recipeId") UUID recipeId);
}
