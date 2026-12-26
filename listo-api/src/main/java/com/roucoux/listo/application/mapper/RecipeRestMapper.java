package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ImportedIngredient;
import com.roucoux.listo.domain.model.ImportedRecipe;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.IngredientView;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.PackWord;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.RecipeLabel;
import com.roucoux.listo.domain.model.RecipeView;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.generated.model.ArticleCreation;
import com.roucoux.listo.generated.model.Author;
import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RecipeRestMapper {

    public RecipeDraft toDraft(com.roucoux.listo.generated.model.RecipeDraft draft) {
        return new RecipeDraft(
                draft.getMutationId(),
                draft.getName(),
                draft.getServings(),
                draft.getMinutes(),
                draft.getLabels().stream()
                        .map(label -> RecipeLabel.ofCode(label.getValue()))
                        .toList(),
                draft.getSourceUrl(),
                draft.getIngredients().stream().map(RecipeRestMapper::toDraft).toList(),
                draft.getSteps());
    }

    public List<com.roucoux.listo.generated.model.Recipe> toRecipes(List<RecipeView> views) {
        return views.stream().map(this::toRecipe).toList();
    }

    public com.roucoux.listo.generated.model.Recipe toRecipe(RecipeView view) {
        Recipe recipe = view.recipe();
        var dto = new com.roucoux.listo.generated.model.Recipe(
                recipe.id(),
                recipe.name(),
                recipe.servings(),
                recipe.labels().stream()
                        .map(label -> com.roucoux.listo.generated.model.RecipeLabel.fromValue(label.code()))
                        .toList(),
                new Author(view.author().id(), view.author().firstName()),
                recipe.createdAt().atOffset(ZoneOffset.UTC),
                view.ingredients().stream().map(RecipeRestMapper::toIngredient).toList(),
                recipe.steps(),
                view.cookedCount());
        dto.setMinutes(recipe.minutes());
        dto.setSourceUrl(recipe.sourceUrl());
        if (view.lastCookedAt() != null) {
            dto.setLastCookedAt(view.lastCookedAt().atOffset(ZoneOffset.UTC));
        }
        return dto;
    }

    public com.roucoux.listo.generated.model.ImportedRecipe toImported(ImportedRecipe recipe) {
        var dto = new com.roucoux.listo.generated.model.ImportedRecipe(
                recipe.name(),
                recipe.site(),
                recipe.sourceUrl(),
                recipe.servings(),
                recipe.ingredients().stream()
                        .map(RecipeRestMapper::toImportedIngredient)
                        .toList(),
                recipe.steps());
        dto.setMinutes(recipe.minutes());
        return dto;
    }

    private static IngredientDraft toDraft(com.roucoux.listo.generated.model.IngredientDraft ingredient) {
        ArticleCreation article = ingredient.getArticle();
        return new IngredientDraft(
                ingredient.getArticleId(),
                article == null
                        ? null
                        : new NewArticle(
                                article.getName(),
                                Aisle.ofCode(article.getAisle().getValue()),
                                Unit.ofCode(article.getUnit().getValue()),
                                article.getPackWord() == null
                                        ? null
                                        : PackWord.ofCode(article.getPackWord().getValue())),
                Measure.ofCode(ingredient.getMeasure().getValue()),
                ingredient.getAmount() == null ? null : BigDecimal.valueOf(ingredient.getAmount()));
    }

    private static com.roucoux.listo.generated.model.Ingredient toIngredient(IngredientView view) {
        Article article = view.article();
        var dto = new com.roucoux.listo.generated.model.Ingredient(
                article.id(),
                article.name(),
                aisle(article.aisle()),
                unit(article.unit()),
                measure(view.ingredient().measure()));
        dto.setPackWord(article.packWord());
        dto.setAmount(amount(view.ingredient().amount()));
        return dto;
    }

    private static com.roucoux.listo.generated.model.ImportedIngredient toImportedIngredient(
            ImportedIngredient ingredient) {
        var dto = new com.roucoux.listo.generated.model.ImportedIngredient(
                ingredient.name(), unit(ingredient.unit()), measure(ingredient.measure()));
        dto.setArticleId(ingredient.articleId());
        if (ingredient.aisle() != null) {
            dto.setAisle(aisle(ingredient.aisle()));
        }
        dto.setAmount(amount(ingredient.amount()));
        if (ingredient.packWord() != null) {
            dto.setPackWord(com.roucoux.listo.generated.model.PackWord.fromValue(ingredient.packWord()));
        }
        return dto;
    }

    private static com.roucoux.listo.generated.model.Aisle aisle(Aisle aisle) {
        return com.roucoux.listo.generated.model.Aisle.fromValue(aisle.code());
    }

    private static com.roucoux.listo.generated.model.Unit unit(Unit unit) {
        return com.roucoux.listo.generated.model.Unit.fromValue(unit.code());
    }

    private static com.roucoux.listo.generated.model.Measure measure(Measure measure) {
        return com.roucoux.listo.generated.model.Measure.fromValue(measure.code());
    }

    private static Double amount(BigDecimal amount) {
        return amount == null ? null : amount.doubleValue();
    }
}
