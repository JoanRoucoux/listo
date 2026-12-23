package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.CookingEntity;
import com.roucoux.listo.adapter.persistence.entity.RecipeEntity;
import com.roucoux.listo.adapter.persistence.entity.RecipeIngredientEntity;
import com.roucoux.listo.adapter.persistence.entity.RecipeStepEntity;
import com.roucoux.listo.adapter.persistence.repository.CookingJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.RecipeIngredientJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.RecipeJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.RecipeStepJpaRepository;
import com.roucoux.listo.domain.model.Cookings;
import com.roucoux.listo.domain.model.Ingredient;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.PlannedRecipe;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.RecipeLabel;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
class RecipePersistenceAdapter implements RecipeRepositoryPort {

    private final RecipeJpaRepository recipes;
    private final RecipeIngredientJpaRepository ingredients;
    private final RecipeStepJpaRepository steps;
    private final CookingJpaRepository cookings;

    RecipePersistenceAdapter(
            RecipeJpaRepository recipes,
            RecipeIngredientJpaRepository ingredients,
            RecipeStepJpaRepository steps,
            CookingJpaRepository cookings) {
        this.recipes = recipes;
        this.ingredients = ingredients;
        this.steps = steps;
        this.cookings = cookings;
    }

    @Override
    public boolean usesArticle(UUID householdId, UUID articleId) {
        return recipes.usesArticle(householdId, articleId);
    }

    @Override
    public List<Recipe> findRecipes(UUID householdId) {
        return toRecipes(recipes.findByHouseholdIdAndRemovedAtIsNull(householdId));
    }

    @Override
    public Optional<Recipe> findRecipe(UUID householdId, UUID recipeId) {
        return recipes.findByIdAndHouseholdIdAndRemovedAtIsNull(recipeId, householdId)
                .map(found -> toRecipes(List.of(found)).getFirst());
    }

    @Override
    public boolean hasRemovedRecipe(UUID householdId, UUID recipeId) {
        return recipes.existsByIdAndHouseholdIdAndRemovedAtNotNull(recipeId, householdId);
    }

    @Override
    public List<PlannedRecipe> findPlanned(UUID householdId, Collection<UUID> recipeIds) {
        return recipes.findByHouseholdIdAndIdIn(householdId, recipeIds).stream()
                .map(found -> new PlannedRecipe(found.id(), found.name(), found.servings(), found.removedAt() != null))
                .toList();
    }

    @Override
    public int countRecipes(UUID householdId) {
        return recipes.countByHouseholdIdAndRemovedAtIsNull(householdId);
    }

    @Override
    public void save(Recipe recipe) {
        recipes.saveAndFlush(new RecipeEntity(
                recipe.id(),
                recipe.householdId(),
                recipe.name(),
                recipe.servings(),
                recipe.minutes(),
                recipe.labels().stream().map(RecipeLabel::code).collect(Collectors.joining(",")),
                recipe.sourceUrl(),
                recipe.authorId(),
                recipe.createdAt(),
                null));
        ingredients.deleteOfRecipe(recipe.id());
        steps.deleteOfRecipe(recipe.id());
        ingredients.saveAll(IntStream.range(0, recipe.ingredients().size())
                .mapToObj(position -> {
                    Ingredient ingredient = recipe.ingredients().get(position);
                    return new RecipeIngredientEntity(
                            recipe.id(),
                            position,
                            ingredient.articleId(),
                            ingredient.measure().code(),
                            ingredient.amount());
                })
                .toList());
        steps.saveAll(IntStream.range(0, recipe.steps().size())
                .mapToObj(position -> new RecipeStepEntity(
                        recipe.id(), position, recipe.steps().get(position)))
                .toList());
    }

    @Override
    public Optional<UUID> findCreatedBy(UUID householdId, UUID mutationId) {
        return recipes.findIdCreatedBy(householdId, mutationId);
    }

    @Override
    public void markCreatedBy(UUID recipeId, UUID mutationId) {
        recipes.markCreatedBy(recipeId, mutationId);
    }

    @Override
    public void removeRecipe(UUID recipeId, Instant removedAt) {
        recipes.findById(recipeId).orElseThrow().remove(removedAt);
    }

    @Override
    public void markSourced(UUID recipeId, Instant sourcedAt) {
        recipes.markSourced(recipeId, sourcedAt);
    }

    @Override
    public List<Cookings> countCookings(Collection<UUID> recipeIds) {
        return cookings.countOf(recipeIds).stream()
                .map(count -> new Cookings(count.recipeId(), Math.toIntExact(count.times()), count.last()))
                .toList();
    }

    @Override
    public boolean hasCooking(UUID householdId, UUID mutationId) {
        return cookings.existsByHouseholdIdAndMutationId(householdId, mutationId);
    }

    @Override
    public void saveCooking(
            UUID householdId, UUID recipeId, UUID cookedBy, Instant cookedAt, UUID mutationId, UUID mealId) {
        cookings.save(
                new CookingEntity(UUID.randomUUID(), householdId, recipeId, cookedBy, cookedAt, mutationId, mealId));
    }

    private List<Recipe> toRecipes(List<RecipeEntity> found) {
        List<UUID> ids = found.stream().map(RecipeEntity::id).toList();
        Map<UUID, List<Ingredient>> taken = ingredients.findByRecipeIdInOrderByRecipeIdAscPositionAsc(ids).stream()
                .collect(Collectors.groupingBy(
                        RecipeIngredientEntity::recipeId,
                        Collectors.mapping(
                                row -> new Ingredient(row.articleId(), Measure.ofCode(row.measure()), row.amount()),
                                Collectors.toList())));
        Map<UUID, List<String>> written = steps.findByRecipeIdInOrderByRecipeIdAscPositionAsc(ids).stream()
                .collect(Collectors.groupingBy(
                        RecipeStepEntity::recipeId, Collectors.mapping(RecipeStepEntity::text, Collectors.toList())));
        return found.stream()
                .map(recipe -> new Recipe(
                        recipe.id(),
                        recipe.householdId(),
                        recipe.name(),
                        recipe.servings(),
                        recipe.minutes(),
                        labels(recipe.labels()),
                        recipe.sourceUrl(),
                        recipe.author(),
                        recipe.createdAt(),
                        taken.getOrDefault(recipe.id(), List.of()),
                        written.getOrDefault(recipe.id(), List.of())))
                .toList();
    }

    private static List<RecipeLabel> labels(String codes) {
        return Arrays.stream(codes.split(","))
                .filter(code -> !code.isEmpty())
                .map(RecipeLabel::ofCode)
                .toList();
    }
}
