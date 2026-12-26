package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.ImportedIngredient;
import com.roucoux.listo.domain.model.ImportedRecipe;
import com.roucoux.listo.domain.model.IngredientLine;
import com.roucoux.listo.domain.model.Measure;
import com.roucoux.listo.domain.model.PackWord;
import com.roucoux.listo.domain.model.ScrapedRecipe;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.domain.port.in.ImportRecipeUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipePagePort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

public class RecipeImportService implements ImportRecipeUseCase {

    private static final int MAX_NAME = 80;
    private static final int MAX_INGREDIENTS = 60;
    private static final int MAX_STEPS = 40;
    private static final int MAX_STEP = 1000;
    private static final int MAX_SERVINGS = 20;
    private static final int SERVINGS_BY_DEFAULT = 4;
    private static final int MAX_MINUTES = 1440;

    private final MemberRepositoryPort members;
    private final ArticleRepositoryPort articles;
    private final RecipePagePort pages;

    public RecipeImportService(MemberRepositoryPort members, ArticleRepositoryPort articles, RecipePagePort pages) {
        this.members = members;
        this.articles = articles;
        this.pages = pages;
    }

    @Override
    public ImportedRecipe importRecipe(UUID memberId, String url) {
        UUID householdId = Memberships.householdOf(members, memberId);
        ScrapedRecipe page = pages.read(url);
        ArticleRecognition recognition = new ArticleRecognition(articles.findArticles(householdId));
        int written = page.servings() == null || page.servings() < 1 ? SERVINGS_BY_DEFAULT : page.servings();
        int servings = Math.min(written, MAX_SERVINGS);
        List<ImportedIngredient> ingredients = page.ingredients().stream()
                .flatMap(line -> IngredientLine.parseAll(line).stream())
                .filter(line -> !ArticleName.fold(line.name()).isEmpty())
                .limit(MAX_INGREDIENTS)
                .map(line -> ingredient(recognition, line, scaled(line.amount(), servings, written)))
                .toList();
        Integer minutes =
                page.minutes() == null || page.minutes() < 1 || page.minutes() > MAX_MINUTES ? null : page.minutes();
        return new ImportedRecipe(
                cut(page.name(), MAX_NAME),
                page.site(),
                page.sourceUrl(),
                servings,
                minutes,
                ingredients,
                page.steps().stream()
                        .limit(MAX_STEPS)
                        .map(step -> cut(step, MAX_STEP))
                        .toList());
    }

    private static ImportedIngredient ingredient(
            ArticleRecognition recognition, IngredientLine line, BigDecimal amount) {
        return recognition
                .find(line.name())
                .map(article -> recognised(article, line.measure(), amount))
                .orElseGet(() -> new ImportedIngredient(
                        line.name(),
                        null,
                        recognition.aisle(line.name()).orElse(null),
                        unitFor(line.measure()),
                        line.measure(),
                        amount,
                        wordFor(line)));
    }

    private static ImportedIngredient recognised(Article article, Measure measure, BigDecimal amount) {
        return new ImportedIngredient(
                article.name(), article.id(), article.aisle(), article.unit(), measure, amount, article.packWord());
    }

    private static String wordFor(IngredientLine line) {
        if (unitFor(line.measure()) != Unit.PACK) {
            return null;
        }
        return line.packWord() == null
                ? PackWord.PAQUET.code()
                : line.packWord().code();
    }

    private static Unit unitFor(Measure measure) {
        return switch (measure) {
            case WEIGHT -> Unit.WEIGHT;
            case VOLUME -> Unit.VOLUME;
            case PACK, CLOVE -> Unit.PACK;
            case PIECE, TABLESPOON, TEASPOON, PINCH -> Unit.PIECE;
        };
    }

    private static BigDecimal scaled(BigDecimal amount, int servings, int written) {
        if (amount == null || servings == written) {
            return amount;
        }
        BigDecimal scaled = amount.multiply(BigDecimal.valueOf(servings))
                .divide(BigDecimal.valueOf(written), 2, RoundingMode.HALF_UP);
        return scaled.signum() == 0 ? null : scaled;
    }

    private static String cut(String text, int length) {
        if (text.length() <= length) {
            return text;
        }
        int end = Character.isHighSurrogate(text.charAt(length - 1)) ? length - 1 : length;
        return text.substring(0, end).strip();
    }
}
