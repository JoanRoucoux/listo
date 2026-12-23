package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.RecipeRestMapper;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.ImportRecipeUseCase;
import com.roucoux.listo.generated.api.RecipeApi;
import com.roucoux.listo.generated.model.CookingReport;
import com.roucoux.listo.generated.model.ImportedRecipe;
import com.roucoux.listo.generated.model.IngredientDraft;
import com.roucoux.listo.generated.model.Recipe;
import com.roucoux.listo.generated.model.RecipeDraft;
import com.roucoux.listo.generated.model.RecipeLink;
import com.roucoux.listo.infrastructure.auth.ImportThrottle;
import com.roucoux.listo.infrastructure.transaction.RecipeTransaction;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class RecipeController implements RecipeApi {

    private final FindMemberUseCase members;
    private final RecipeTransaction recipes;
    private final ImportRecipeUseCase imports;
    private final ImportThrottle throttle;
    private final RecipeRestMapper mapper;

    RecipeController(
            FindMemberUseCase members,
            RecipeTransaction recipes,
            ImportRecipeUseCase imports,
            ImportThrottle throttle,
            RecipeRestMapper mapper) {
        this.members = members;
        this.recipes = recipes;
        this.imports = imports;
        this.throttle = throttle;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<List<Recipe>> listRecipes() {
        return ResponseEntity.ok(mapper.toRecipes(recipes.recipes(memberId())));
    }

    @Override
    public ResponseEntity<Recipe> createRecipe(RecipeDraft draft) {
        check(draft);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toRecipe(recipes.create(memberId(), mapper.toDraft(draft))));
    }

    @Override
    public ResponseEntity<Recipe> replaceRecipe(UUID recipeId, RecipeDraft draft) {
        check(draft);
        return ResponseEntity.ok(mapper.toRecipe(recipes.update(memberId(), recipeId, mapper.toDraft(draft))));
    }

    @Override
    public ResponseEntity<Void> removeRecipe(UUID recipeId) {
        recipes.removeRecipe(memberId(), recipeId);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Recipe> cookRecipe(UUID recipeId, CookingReport report) {
        return ResponseEntity.ok(
                mapper.toRecipe(recipes.cook(memberId(), recipeId, report.getMutationId(), report.getMealId())));
    }

    @Override
    public ResponseEntity<ImportedRecipe> importRecipe(RecipeLink link) {
        UUID memberId = memberId();
        Duration wait = throttle.admit(memberId);
        if (!wait.isZero()) {
            throw new TooManyImports(wait);
        }
        return ResponseEntity.ok(mapper.toImported(imports.importRecipe(memberId, link.getUrl())));
    }

    private UUID memberId() {
        return CurrentMember.of(members).id();
    }

    private static void check(RecipeDraft draft) {
        Bodies.withoutNull(draft.getLabels());
        Bodies.withoutNull(draft.getSteps());
        for (IngredientDraft ingredient : Bodies.withoutNull(draft.getIngredients())) {
            if ((ingredient.getArticleId() == null) == (ingredient.getArticle() == null)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Exactly one of articleId and article");
            }
        }
    }
}
