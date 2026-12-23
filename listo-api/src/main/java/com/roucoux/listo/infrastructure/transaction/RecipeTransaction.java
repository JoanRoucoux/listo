package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.RecipeView;
import com.roucoux.listo.domain.port.in.CookRecipeUseCase;
import com.roucoux.listo.domain.port.in.CreateRecipeUseCase;
import com.roucoux.listo.domain.port.in.ListRecipesUseCase;
import com.roucoux.listo.domain.port.in.RemoveRecipeUseCase;
import com.roucoux.listo.domain.port.in.UpdateRecipeUseCase;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RecipeTransaction {

    private final ListRecipesUseCase reading;
    private final CreateRecipeUseCase creating;
    private final UpdateRecipeUseCase updating;
    private final RemoveRecipeUseCase removing;
    private final CookRecipeUseCase cooking;

    RecipeTransaction(
            ListRecipesUseCase reading,
            CreateRecipeUseCase creating,
            UpdateRecipeUseCase updating,
            RemoveRecipeUseCase removing,
            CookRecipeUseCase cooking) {
        this.reading = reading;
        this.creating = creating;
        this.updating = updating;
        this.removing = removing;
        this.cooking = cooking;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<RecipeView> recipes(UUID memberId) {
        return reading.recipes(memberId);
    }

    @Transactional
    public RecipeView create(UUID memberId, RecipeDraft draft) {
        return creating.create(memberId, draft);
    }

    @Transactional
    public RecipeView update(UUID memberId, UUID recipeId, RecipeDraft draft) {
        return updating.update(memberId, recipeId, draft);
    }

    @Transactional
    public void removeRecipe(UUID memberId, UUID recipeId) {
        removing.removeRecipe(memberId, recipeId);
    }

    @Transactional
    public RecipeView cook(UUID memberId, UUID recipeId, UUID mutationId, UUID mealId) {
        return cooking.cook(memberId, recipeId, mutationId, mealId);
    }
}
