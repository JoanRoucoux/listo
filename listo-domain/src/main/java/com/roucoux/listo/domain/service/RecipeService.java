package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.InvalidNameException;
import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import com.roucoux.listo.domain.exception.business.RecipeLimitException;
import com.roucoux.listo.domain.exception.business.RecipeNotFoundException;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.Cookings;
import com.roucoux.listo.domain.model.Ingredient;
import com.roucoux.listo.domain.model.IngredientDraft;
import com.roucoux.listo.domain.model.IngredientView;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Names;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.RecipeDraft;
import com.roucoux.listo.domain.model.RecipeView;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.domain.model.Week;
import com.roucoux.listo.domain.port.in.CookRecipeUseCase;
import com.roucoux.listo.domain.port.in.CreateRecipeUseCase;
import com.roucoux.listo.domain.port.in.ListRecipesUseCase;
import com.roucoux.listo.domain.port.in.RemoveRecipeUseCase;
import com.roucoux.listo.domain.port.in.UpdateRecipeUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MealRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class RecipeService
        implements ListRecipesUseCase,
                CreateRecipeUseCase,
                UpdateRecipeUseCase,
                RemoveRecipeUseCase,
                CookRecipeUseCase {

    private static final int MAX_RECIPES = 1000;

    private static final Pattern FORBIDDEN_IN_A_STEP = Pattern.compile("[\\p{Cc}\\p{Cs}&&[^\\n\\t]]");

    private static final Map<Unit, Integer> USUAL_QUANTITIES =
            Map.of(Unit.PIECE, 1, Unit.WEIGHT, 250, Unit.VOLUME, 50, Unit.PACK, 1);

    private final MemberRepositoryPort members;
    private final CatalogueChanges catalogue;
    private final HouseholdRepositoryPort households;
    private final ArticleRepositoryPort articles;
    private final RecipeRepositoryPort recipes;
    private final ListRecipeRepositoryPort listRecipes;
    private final ShoppingListRepositoryPort lists;
    private final ListEventPort events;
    private final MealRepositoryPort meals;
    private final Clock clock;
    private final ZoneId zone;

    public RecipeService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            RecipeRepositoryPort recipes,
            ListRecipeRepositoryPort listRecipes,
            ShoppingListRepositoryPort lists,
            ListEventPort events,
            MealRepositoryPort meals,
            Clock clock,
            ZoneId zone) {
        this.members = members;
        this.households = households;
        this.articles = articles;
        this.recipes = recipes;
        this.listRecipes = listRecipes;
        this.lists = lists;
        this.events = events;
        this.meals = meals;
        this.clock = clock;
        this.zone = zone;
        this.catalogue = new CatalogueChanges(articles, lists, recipes, events, clock);
    }

    @Override
    public List<RecipeView> recipes(UUID memberId) {
        UUID householdId = Memberships.householdOf(members, memberId);
        return views(householdId, recipes.findRecipes(householdId)).stream()
                .sorted(Comparator.<RecipeView, String>comparing(
                                view -> ArticleName.fold(view.recipe().name()))
                        .thenComparing(view -> view.recipe().createdAt()))
                .toList();
    }

    @Override
    public RecipeView create(UUID memberId, RecipeDraft draft) {
        Member author = locked(memberId);
        if (draft.mutationId() != null) {
            Optional<UUID> created = recipes.findCreatedBy(author.householdId(), draft.mutationId());
            if (created.isPresent()) {
                return view(found(author.householdId(), created.get()));
            }
        }
        if (recipes.countRecipes(author.householdId()) >= MAX_RECIPES) {
            throw new RecipeLimitException();
        }
        Recipe recipe = written(
                new Recipe(
                        UUID.randomUUID(),
                        author.householdId(),
                        "",
                        draft.servings(),
                        null,
                        List.of(),
                        null,
                        memberId,
                        clock.instant(),
                        List.of(),
                        List.of()),
                draft,
                author);
        recipes.save(recipe);
        if (draft.mutationId() != null) {
            recipes.markCreatedBy(recipe.id(), draft.mutationId());
        }
        announce(author);
        return view(recipe);
    }

    @Override
    public RecipeView update(UUID memberId, UUID recipeId, RecipeDraft draft) {
        Member author = locked(memberId);
        Recipe current = found(author.householdId(), recipeId);
        Recipe updated = written(current, draft, author);
        if (updated.equals(current)) {
            return view(current);
        }
        recipes.save(updated);
        if (current.sourceUrl() != null) {
            recipes.markSourced(recipeId, current.createdAt());
        } else if (updated.sourceUrl() != null) {
            recipes.markSourced(recipeId, clock.instant());
        }
        announce(author);
        boolean renamed = !updated.name().equals(current.name());
        if ((renamed || updated.servings() != current.servings()) && meals.hasMealsOf(author.householdId(), recipeId)) {
            announce(author, ListEvent.Type.MENU_CHANGED);
        }
        if (renamed) {
            changeListsWith(author, recipeId);
        }
        return view(updated);
    }

    @Override
    public void removeRecipe(UUID memberId, UUID recipeId) {
        Member author = locked(memberId);
        if (recipes.findRecipe(author.householdId(), recipeId).isEmpty()) {
            if (recipes.hasRemovedRecipe(author.householdId(), recipeId)) {
                return;
            }
            throw new RecipeNotFoundException();
        }
        recipes.removeRecipe(recipeId, clock.instant());
        announce(author);
        changeListsWith(author, recipeId);
    }

    @Override
    public RecipeView cook(UUID memberId, UUID recipeId, UUID mutationId, UUID mealId) {
        Member author = locked(memberId);
        Recipe recipe = found(author.householdId(), recipeId);
        if (!recipes.hasCooking(author.householdId(), mutationId)) {
            Instant now = clock.instant();
            Optional<Meal> marked = mealToMark(author.householdId(), recipeId, mealId, now);
            marked.ifPresent(meal -> meals.save(meal.cooked(now)));
            recipes.saveCooking(
                    author.householdId(),
                    recipeId,
                    memberId,
                    now,
                    mutationId,
                    marked.map(Meal::id).orElse(null));
            announce(author);
            if (marked.isPresent()) {
                announce(author, ListEvent.Type.MENU_CHANGED);
            }
        }
        return view(recipe);
    }

    private Recipe written(Recipe recipe, RecipeDraft draft, Member author) {
        String name = Names.normalize(draft.name());
        if (ArticleName.fold(name).isEmpty()) {
            throw new InvalidNameException();
        }
        String source = source(draft.sourceUrl());
        List<String> steps = draft.steps().stream().map(RecipeService::step).toList();
        List<Ingredient> ingredients = draft.ingredients().stream()
                .map(ingredient -> ingredient(author, ingredient))
                .toList();
        return new Recipe(
                recipe.id(),
                recipe.householdId(),
                name,
                draft.servings(),
                draft.minutes(),
                draft.labels().stream().distinct().sorted().toList(),
                source,
                recipe.authorId(),
                recipe.createdAt(),
                ingredients,
                steps);
    }

    private Ingredient ingredient(Member author, IngredientDraft draft) {
        BigDecimal amount = draft.amount();
        if ((draft.articleId() == null) == (draft.article() == null)
                || amount != null && amount.stripTrailingZeros().scale() > 2) {
            throw new InvalidRequestException();
        }
        Article article = draft.articleId() != null
                ? articles.findArticle(author.householdId(), draft.articleId())
                        .orElseThrow(ArticleNotFoundException::new)
                : reusedOrNew(author, draft);
        return new Ingredient(article.id(), draft.measure(), amount);
    }

    private Article reusedOrNew(Member author, IngredientDraft draft) {
        Article wanted = Article.create(author.householdId(), draft.article());
        return articles.findArticleNamed(author.householdId(), wanted.name())
                .or(() -> catalogue.bringBack(author, wanted, null))
                .orElseGet(() -> {
                    Article article = wanted.usuallyTaken(USUAL_QUANTITIES.get(wanted.unit()));
                    articles.save(article);
                    return article;
                });
    }

    private static String source(String address) {
        if (address == null) {
            return null;
        }
        try {
            URI uri = new URI(address);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if ((scheme.equals("http") || scheme.equals("https")) && uri.getRawAuthority() != null) {
                return address;
            }
        } catch (URISyntaxException malformed) {
            throw new InvalidRequestException();
        }
        throw new InvalidRequestException();
    }

    private static String step(String raw) {
        String step = raw.replace("\r\n", "\n").replace('\r', '\n').strip();
        if (Names.isBlank(step) || FORBIDDEN_IN_A_STEP.matcher(step).find()) {
            throw new InvalidRequestException();
        }
        return step;
    }

    private Recipe found(UUID householdId, UUID recipeId) {
        return recipes.findRecipe(householdId, recipeId).orElseThrow(RecipeNotFoundException::new);
    }

    private RecipeView view(Recipe recipe) {
        return views(recipe.householdId(), List.of(recipe)).getFirst();
    }

    private List<RecipeView> views(UUID householdId, List<Recipe> found) {
        Map<UUID, Cookings> cooked = recipes
                .countCookings(found.stream().map(Recipe::id).toList())
                .stream()
                .collect(Collectors.toMap(Cookings::recipeId, Function.identity()));
        Map<UUID, Article> known = articles
                .findArticlesById(
                        householdId,
                        found.stream()
                                .flatMap(recipe -> recipe.ingredients().stream())
                                .map(Ingredient::articleId)
                                .distinct()
                                .toList())
                .stream()
                .collect(Collectors.toMap(Article::id, Function.identity()));
        Map<UUID, Member> people = members.findByHousehold(householdId).stream()
                .collect(Collectors.toMap(Member::id, Function.identity()));
        return found.stream()
                .map(recipe -> {
                    Cookings cookings = cooked.get(recipe.id());
                    return new RecipeView(
                            recipe,
                            people.get(recipe.authorId()),
                            recipe.ingredients().stream()
                                    .map(ingredient ->
                                            new IngredientView(ingredient, known.get(ingredient.articleId())))
                                    .toList(),
                            cookings == null ? 0 : cookings.count(),
                            cookings == null ? null : cookings.last());
                })
                .toList();
    }

    private void changeListsWith(Member author, UUID recipeId) {
        for (ShoppingList list : listRecipes.findActiveListsWith(author.householdId(), recipeId)) {
            ShoppingList changed =
                    list.changed(lists.findItems(list.id()).stream().anyMatch(ListItem::isTaken), clock.instant());
            lists.save(changed);
            events.publish(new ListEvent(
                    ListEvent.Type.LIST_CHANGED, author.householdId(), changed, author, null, null, null));
        }
    }

    private Optional<Meal> mealToMark(UUID householdId, UUID recipeId, UUID mealId, Instant now) {
        Optional<Meal> wanted;
        if (mealId != null) {
            wanted = meals.findMeal(householdId, mealId)
                    .filter(meal -> meal.recipeId().equals(recipeId));
        } else {
            LocalDate today = LocalDate.ofInstant(now, zone);
            wanted = meals.findMeals(householdId, Week.of(today).monday(), today).stream()
                    .filter(meal -> meal.recipeId().equals(recipeId) && meal.cookedAt() == null)
                    .min(Comparator.comparing(Meal::day).thenComparing(Meal::slot));
        }
        return wanted.filter(meal -> meal.cookedAt() == null);
    }

    private void announce(Member author) {
        announce(author, ListEvent.Type.RECIPES_CHANGED);
    }

    private void announce(Member author, ListEvent.Type type) {
        events.publish(new ListEvent(type, author.householdId(), null, author, null, null, null));
    }

    private Member locked(UUID memberId) {
        Member author = Memberships.housedMember(members, memberId);
        households.lock(author.householdId());
        return author;
    }
}
