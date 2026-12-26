package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.Cookings;
import com.roucoux.listo.domain.model.Counting;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListRecipe;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NotebookFacts;
import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.model.PlannedRecipe;
import com.roucoux.listo.domain.model.Recipe;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.Shopping;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MealRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.NotebookFactsPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class InMemory
        implements MemberRepositoryPort,
                InvitationRepositoryPort,
                HouseholdRepositoryPort,
                PasskeyRepositoryPort,
                ArticleRepositoryPort,
                ShoppingListRepositoryPort,
                RecipeRepositoryPort,
                ListRecipeRepositoryPort,
                MealRepositoryPort,
                NotebookFactsPort,
                ListEventPort {

    final Map<UUID, Member> members = new LinkedHashMap<>();
    final Map<UUID, Invitation> invitations = new LinkedHashMap<>();
    final Map<UUID, Household> households = new LinkedHashMap<>();
    final Map<UUID, Store> stores = new LinkedHashMap<>();
    final Map<UUID, Instant> removed = new LinkedHashMap<>();
    final List<UUID> locks = new ArrayList<>();
    final Map<String, List<Passkey>> passkeys = new LinkedHashMap<>();
    final List<String> forgotten = new ArrayList<>();
    final MovingClock clock = new MovingClock();
    final Map<UUID, Article> articles = new LinkedHashMap<>();
    final Map<UUID, Instant> removedArticles = new LinkedHashMap<>();
    final Map<UUID, ShoppingList> lists = new LinkedHashMap<>();
    final Map<UUID, ListItem> items = new LinkedHashMap<>();
    final Map<List<UUID>, Mutation> mutations = new LinkedHashMap<>();

    final List<ListEvent> events = new ArrayList<>();
    final Map<UUID, Recipe> recipes = new LinkedHashMap<>();
    final Map<UUID, Instant> removedRecipes = new LinkedHashMap<>();
    final Map<List<UUID>, UUID> createdRecipes = new LinkedHashMap<>();
    final Map<List<UUID>, Cooking> cookings = new LinkedHashMap<>();
    final Map<List<UUID>, ListRecipe> listRecipes = new LinkedHashMap<>();
    final Map<List<UUID>, Share> shares = new LinkedHashMap<>();
    final List<Integer> checks = new ArrayList<>();
    final Map<UUID, List<NotebookFacts.CupboardSkip>> skips = new LinkedHashMap<>();
    final Map<UUID, Instant> ordered = new LinkedHashMap<>();
    final Map<UUID, Instant> sourced = new LinkedHashMap<>();
    final Map<UUID, Meal> meals = new LinkedHashMap<>();
    final Map<UUID, Instant> removedMeals = new LinkedHashMap<>();

    record Cooking(UUID recipeId, UUID cookedBy, Instant cookedAt, UUID mealId) {}

    record Mutation(UUID articleId, Instant appliedAt) {}

    @Override
    public void publish(ListEvent event) {
        events.add(event);
    }

    void addPasskey(String username, String id) {
        passkeys.computeIfAbsent(username, key -> new ArrayList<>())
                .add(new Passkey(id, "iPhone", clock.instant(), null));
    }

    List<String> passkeyIds(String username) {
        return findPasskeysOf(username).stream().map(Passkey::id).toList();
    }

    @Override
    public Optional<Member> findByUsername(String username) {
        return members.values().stream()
                .filter(member -> member.username().equals(username))
                .findFirst();
    }

    @Override
    public void lockEnrolments() {}

    @Override
    public Optional<Member> findById(UUID id) {
        return Optional.ofNullable(members.get(id));
    }

    @Override
    public Optional<Member> lockById(UUID id) {
        return findById(id);
    }

    @Override
    public Optional<Member> findByRecoveryCodeHash(String hash) {
        return members.values().stream()
                .filter(member -> hash.equals(member.recoveryCodeHash()))
                .findFirst();
    }

    @Override
    public Optional<Member> findUnenrolledFounder() {
        return members.values().stream()
                .filter(member ->
                        !member.isEnrolled() && findByMemberId(member.id()).isEmpty())
                .findFirst();
    }

    @Override
    public boolean anyEnrolled() {
        return members.values().stream().anyMatch(Member::isEnrolled);
    }

    @Override
    public boolean isUsernameTaken(String username, UUID exceptMemberId) {
        return members.values().stream()
                .anyMatch(member ->
                        member.username().equals(username) && !member.id().equals(exceptMemberId));
    }

    @Override
    public List<Member> findByHousehold(UUID householdId) {
        return members.values().stream()
                .filter(member -> Objects.equals(householdId, member.householdId()))
                .sorted(Comparator.comparing(Member::enrolledAt))
                .toList();
    }

    @Override
    public void save(Member member) {
        members.put(member.id(), member);
    }

    @Override
    public Optional<Invitation> findByTokenHash(String tokenHash) {
        return invitations.values().stream()
                .filter(invitation -> invitation.tokenHash().equals(tokenHash))
                .findFirst();
    }

    @Override
    public Optional<Invitation> findByMemberId(UUID memberId) {
        return invitations.values().stream()
                .filter(invitation -> memberId.equals(invitation.memberId()))
                .findFirst();
    }

    @Override
    public void save(Invitation invitation) {
        invitations.put(invitation.id(), invitation);
    }

    @Override
    public Optional<Household> findHousehold(UUID id) {
        return Optional.ofNullable(households.get(id));
    }

    @Override
    public void lock(UUID householdId) {
        locks.add(householdId);
    }

    @Override
    public List<Store> findStores(UUID householdId) {
        return stores.values().stream()
                .filter(store -> store.householdId().equals(householdId) && !removed.containsKey(store.id()))
                .sorted(Comparator.comparing(Store::createdAt))
                .toList();
    }

    @Override
    public Optional<Store> findStore(UUID householdId, UUID storeId) {
        return findStores(householdId).stream()
                .filter(store -> store.id().equals(storeId))
                .findFirst();
    }

    @Override
    public boolean hasRemovedStore(UUID householdId, UUID storeId) {
        return removed.containsKey(storeId) && stores.get(storeId).householdId().equals(householdId);
    }

    @Override
    public void rename(UUID storeId, String name) {
        Store store = stores.get(storeId);
        stores.put(storeId, new Store(storeId, store.householdId(), name, store.createdAt(), store.aisles()));
    }

    @Override
    public void remove(UUID storeId, Instant removedAt) {
        removed.put(storeId, removedAt);
    }

    @Override
    public void save(Household household) {
        households.put(household.id(), household);
    }

    @Override
    public void save(Store store) {
        stores.put(store.id(), store);
    }

    @Override
    public List<Passkey> findPasskeysOf(String username) {
        return List.copyOf(passkeys.getOrDefault(username, List.of()));
    }

    @Override
    public void delete(String passkeyId) {
        passkeys.values().forEach(list -> list.removeIf(passkey -> passkey.id().equals(passkeyId)));
    }

    @Override
    public void forgetUser(String username) {
        forgotten.add(username);
        passkeys.remove(username);
    }

    @Override
    public void replaceAisles(UUID storeId, List<Aisle> aisles, Instant at) {
        ordered.putIfAbsent(storeId, at);
        Store store = stores.get(storeId);
        stores.put(storeId, new Store(storeId, store.householdId(), store.name(), store.createdAt(), aisles));
    }

    @Override
    public List<Article> findArticles(UUID householdId) {
        return articles.values().stream()
                .filter(article ->
                        article.householdId().equals(householdId) && !removedArticles.containsKey(article.id()))
                .sorted(Comparator.comparingInt(Article::uses)
                        .reversed()
                        .thenComparing(article -> ArticleName.fold(article.name())))
                .toList();
    }

    @Override
    public List<Article> findArticlesById(UUID householdId, Collection<UUID> ids) {
        return articles.values().stream()
                .filter(article -> article.householdId().equals(householdId) && ids.contains(article.id()))
                .toList();
    }

    @Override
    public List<Article> findKeptArticlesById(UUID householdId, Collection<UUID> ids) {
        return findArticles(householdId).stream()
                .filter(article -> ids.contains(article.id()))
                .toList();
    }

    @Override
    public Optional<Article> findRemovedArticle(UUID householdId, String name, Unit unit) {
        return articles.values().stream()
                .filter(article -> article.householdId().equals(householdId)
                        && article.unit() == unit
                        && removedArticles.containsKey(article.id())
                        && ArticleName.fold(article.name()).equals(ArticleName.fold(name)))
                .max(Comparator.comparing(article -> removedArticles.get(article.id())));
    }

    @Override
    public void removeArticle(UUID articleId, Instant removedAt) {
        removedArticles.put(articleId, removedAt);
    }

    @Override
    public void restoreArticle(UUID articleId) {
        removedArticles.remove(articleId);
    }

    @Override
    public Optional<Article> findArticle(UUID householdId, UUID id) {
        return Optional.ofNullable(articles.get(id))
                .filter(article -> article.householdId().equals(householdId));
    }

    @Override
    public boolean hasArticleNamed(UUID householdId, String name) {
        return findArticles(householdId).stream()
                .anyMatch(article -> ArticleName.fold(article.name()).equals(ArticleName.fold(name)));
    }

    @Override
    public void save(Article article) {
        articles.put(article.id(), article);
    }

    @Override
    public void copyStarterCatalogue(UUID householdId) {
        save(new Article(UUID.randomUUID(), householdId, "Lait", Aisle.FRESH, Unit.VOLUME, null, 100, 1));
    }

    @Override
    public ShoppingList findActive(UUID storeId) {
        return lists.values().stream()
                .filter(list -> list.storeId().equals(storeId) && list.finishedAt() == null)
                .findFirst()
                .orElseThrow();
    }

    @Override
    public List<ShoppingList> findActiveListsShowing(UUID householdId, UUID articleId) {
        return lists.values().stream()
                .filter(list ->
                        list.finishedAt() == null && belongs(list, householdId) && !removed.containsKey(list.storeId()))
                .filter(list -> findItems(list.id()).stream()
                        .anyMatch(item -> item.articleId().equals(articleId)))
                .toList();
    }

    @Override
    public boolean hasFinished(UUID householdId) {
        return lists.values().stream().anyMatch(list -> list.finishedAt() != null && belongs(list, householdId));
    }

    @Override
    public List<ShoppingList> findFinished(UUID storeId, int limit) {
        return lists.values().stream()
                .filter(list -> list.storeId().equals(storeId) && list.finishedAt() != null)
                .sorted(Comparator.comparing(ShoppingList::finishedAt).reversed())
                .limit(limit)
                .toList();
    }

    @Override
    public List<ListItem> findTakenItems(Collection<UUID> listIds) {
        return items.values().stream()
                .filter(item -> listIds.contains(item.listId()) && item.isTaken())
                .sorted(Comparator.comparing(ListItem::addedAt))
                .toList();
    }

    @Override
    public List<Shopping> findTimed(UUID householdId, int minimumTaken) {
        return lists.values().stream()
                .filter(list -> belongs(list, householdId) && list.finishedAt() != null && list.startedAt() != null)
                .filter(list -> findTakenItems(List.of(list.id())).size() >= minimumTaken)
                .map(list -> new Shopping(list.startedAt(), list.finishedAt()))
                .toList();
    }

    @Override
    public Optional<ShoppingList> findList(UUID householdId, UUID listId) {
        return Optional.ofNullable(lists.get(listId)).filter(list -> belongs(list, householdId));
    }

    @Override
    public Optional<ShoppingList> findListOfItem(UUID householdId, UUID itemId) {
        return Optional.ofNullable(items.get(itemId)).flatMap(item -> findList(householdId, item.listId()));
    }

    @Override
    public Map<UUID, Integer> countLeft(Collection<UUID> storeIds) {
        return storeIds.stream()
                .collect(Collectors.toMap(
                        Function.identity(),
                        storeId -> (int) findItems(findActive(storeId).id()).stream()
                                .filter(item -> !item.isTaken())
                                .count()));
    }

    private boolean belongs(ShoppingList list, UUID householdId) {
        return stores.get(list.storeId()).householdId().equals(householdId);
    }

    @Override
    public List<ListItem> findItems(UUID listId) {
        return items.values().stream()
                .filter(item -> item.listId().equals(listId))
                .sorted(Comparator.comparing(ListItem::addedAt))
                .toList();
    }

    @Override
    public void save(ShoppingList list) {
        lists.put(list.id(), list);
    }

    @Override
    public void keepCountingOfFinished(UUID householdId, UUID articleId, Counting counting) {
        List<ListItem> found = items.values().stream()
                .filter(item -> item.articleId().equals(articleId) && item.boughtAs() == null)
                .filter(item -> {
                    ShoppingList list = lists.get(item.listId());
                    return list.finishedAt() != null && belongs(list, householdId);
                })
                .toList();
        found.forEach(item -> items.put(
                item.id(),
                new ListItem(
                        item.id(),
                        item.listId(),
                        item.articleId(),
                        item.quantity(),
                        item.addedBy(),
                        item.addedAt(),
                        item.takenBy(),
                        item.takenAt(),
                        item.carried(),
                        counting)));
    }

    @Override
    public Set<UUID> findListedRecipes(UUID householdId) {
        return lists.values().stream()
                .filter(list ->
                        list.finishedAt() == null && belongs(list, householdId) && !removed.containsKey(list.storeId()))
                .flatMap(list -> findShares(list.id()).stream())
                .map(Share::recipeId)
                .collect(Collectors.toSet());
    }

    @Override
    public Map<UUID, Instant> findBoughtRecipes(UUID householdId, Instant since) {
        Map<UUID, Instant> bought = new LinkedHashMap<>();
        lists.values().stream()
                .filter(list -> list.finishedAt() != null && belongs(list, householdId))
                .filter(list -> !list.finishedAt().isBefore(since))
                .forEach(list -> findShares(list.id()).stream()
                        .filter(share -> items.get(share.itemId()).isTaken())
                        .filter(share -> listRecipes.containsKey(List.of(list.id(), share.recipeId())))
                        .forEach(share -> bought.merge(
                                share.recipeId(),
                                list.finishedAt(),
                                (one, other) -> one.isAfter(other) ? one : other)));
        return bought;
    }

    @Override
    public void save(ListItem item) {
        items.put(item.id(), item);
    }

    @Override
    public void deleteItem(UUID itemId) {
        items.remove(itemId);
    }

    @Override
    public Optional<UUID> findMutatedArticle(UUID householdId, UUID mutationId) {
        return Optional.ofNullable(mutations.get(List.of(householdId, mutationId)))
                .map(Mutation::articleId);
    }

    @Override
    public void saveMutation(UUID householdId, UUID mutationId, UUID articleId, Instant appliedAt) {
        mutations.put(List.of(householdId, mutationId), new Mutation(articleId, appliedAt));
    }

    @Override
    public void deleteMutationsBefore(UUID householdId, Instant limit) {
        mutations
                .entrySet()
                .removeIf(entry -> entry.getKey().get(0).equals(householdId)
                        && entry.getValue().appliedAt().isBefore(limit));
    }

    @Override
    public boolean hasMutation(UUID householdId, UUID mutationId) {
        return mutations.containsKey(List.of(householdId, mutationId));
    }

    @Override
    public Optional<Article> findArticleNamed(UUID householdId, String name) {
        return findArticles(householdId).stream()
                .filter(article -> ArticleName.fold(article.name()).equals(ArticleName.fold(name)))
                .findFirst();
    }

    @Override
    public List<Recipe> findRecipes(UUID householdId) {
        return recipes.values().stream()
                .filter(recipe -> recipe.householdId().equals(householdId) && !removedRecipes.containsKey(recipe.id()))
                .toList();
    }

    @Override
    public Optional<Recipe> findRecipe(UUID householdId, UUID recipeId) {
        return findRecipes(householdId).stream()
                .filter(recipe -> recipe.id().equals(recipeId))
                .findFirst();
    }

    @Override
    public boolean hasRemovedRecipe(UUID householdId, UUID recipeId) {
        return removedRecipes.containsKey(recipeId)
                && recipes.get(recipeId).householdId().equals(householdId);
    }

    @Override
    public boolean usesArticle(UUID householdId, UUID articleId) {
        return findRecipes(householdId).stream()
                .anyMatch(recipe -> recipe.ingredients().stream()
                        .anyMatch(ingredient -> ingredient.articleId().equals(articleId)));
    }

    @Override
    public int countRecipes(UUID householdId) {
        return findRecipes(householdId).size();
    }

    @Override
    public void save(Recipe recipe) {
        recipes.put(recipe.id(), recipe);
    }

    @Override
    public Optional<UUID> findCreatedBy(UUID householdId, UUID mutationId) {
        return Optional.ofNullable(createdRecipes.get(List.of(householdId, mutationId)));
    }

    @Override
    public void markCreatedBy(UUID recipeId, UUID mutationId) {
        createdRecipes.put(List.of(recipes.get(recipeId).householdId(), mutationId), recipeId);
    }

    @Override
    public void removeRecipe(UUID recipeId, Instant removedAt) {
        removedRecipes.put(recipeId, removedAt);
    }

    @Override
    public List<Cookings> countCookings(Collection<UUID> recipeIds) {
        return cookings.values().stream()
                .filter(cooking -> recipeIds.contains(cooking.recipeId()))
                .collect(Collectors.groupingBy(Cooking::recipeId))
                .entrySet()
                .stream()
                .map(entry -> new Cookings(
                        entry.getKey(),
                        entry.getValue().size(),
                        entry.getValue().stream()
                                .map(Cooking::cookedAt)
                                .max(Comparator.naturalOrder())
                                .orElseThrow()))
                .toList();
    }

    @Override
    public boolean hasCooking(UUID householdId, UUID mutationId) {
        return cookings.containsKey(List.of(householdId, mutationId));
    }

    @Override
    public void saveCooking(
            UUID householdId, UUID recipeId, UUID cookedBy, Instant cookedAt, UUID mutationId, UUID mealId) {
        cookings.put(List.of(householdId, mutationId), new Cooking(recipeId, cookedBy, cookedAt, mealId));
    }

    @Override
    public List<ListRecipe> findListRecipes(UUID listId) {
        return listRecipes.entrySet().stream()
                .filter(entry -> entry.getKey().get(0).equals(listId))
                .map(Map.Entry::getValue)
                .filter(found -> !removedRecipes.containsKey(found.recipeId()))
                .map(found -> new ListRecipe(
                        found.recipeId(), recipes.get(found.recipeId()).name(), found.servings(), found.addedAt()))
                .sorted(Comparator.comparing(ListRecipe::addedAt))
                .toList();
    }

    @Override
    public List<Share> findShares(UUID listId) {
        return shares.values().stream()
                .filter(share -> items.get(share.itemId()).listId().equals(listId))
                .toList();
    }

    @Override
    public List<ShoppingList> findActiveListsWith(UUID householdId, UUID recipeId) {
        return lists.values().stream()
                .filter(list -> list.finishedAt() == null && belongs(list, householdId))
                .filter(list -> findShares(list.id()).stream()
                        .anyMatch(share -> share.recipeId().equals(recipeId)))
                .toList();
    }

    @Override
    public void saveListRecipe(UUID listId, ListRecipe recipe) {
        listRecipes.put(List.of(listId, recipe.recipeId()), recipe);
    }

    @Override
    public void deleteListRecipe(UUID listId, UUID recipeId) {
        listRecipes.remove(List.of(listId, recipeId));
    }

    @Override
    public void saveShare(Share share) {
        shares.put(List.of(share.itemId(), share.recipeId()), share);
    }

    @Override
    public void deleteShare(UUID itemId, UUID recipeId) {
        shares.remove(List.of(itemId, recipeId));
    }

    @Override
    public void deleteShares(UUID itemId) {
        shares.keySet().removeIf(key -> key.get(0).equals(itemId));
    }

    @Override
    public void saveCupboardCheck(UUID householdId, Instant checkedAt, int skipped) {
        checks.add(skipped);
        skips.computeIfAbsent(householdId, key -> new ArrayList<>())
                .add(new NotebookFacts.CupboardSkip(checkedAt, skipped));
    }

    @Override
    public List<PlannedRecipe> findPlanned(UUID householdId, Collection<UUID> recipeIds) {
        return recipes.values().stream()
                .filter(recipe -> recipe.householdId().equals(householdId) && recipeIds.contains(recipe.id()))
                .map(recipe -> new PlannedRecipe(
                        recipe.id(), recipe.name(), recipe.servings(), removedRecipes.containsKey(recipe.id())))
                .toList();
    }

    private Stream<Meal> mealsOf(UUID householdId) {
        return meals.values().stream()
                .filter(meal -> meal.householdId().equals(householdId) && !removedMeals.containsKey(meal.id()));
    }

    @Override
    public List<Meal> findMeals(UUID householdId, LocalDate from, LocalDate to) {
        return mealsOf(householdId)
                .filter(meal -> !meal.day().isBefore(from) && !meal.day().isAfter(to))
                .toList();
    }

    @Override
    public Optional<Meal> findMeal(UUID householdId, UUID mealId) {
        return mealsOf(householdId).filter(meal -> meal.id().equals(mealId)).findFirst();
    }

    @Override
    public boolean hasPlanned(UUID householdId, UUID mutationId) {
        return meals.values().stream()
                .anyMatch(meal -> meal.householdId().equals(householdId)
                        && meal.mutationId().equals(mutationId));
    }

    @Override
    public List<LocalDate> findPlannedDaysBefore(UUID householdId, LocalDate before, int limit) {
        return mealsOf(householdId)
                .map(Meal::day)
                .filter(day -> day.isBefore(before))
                .distinct()
                .sorted(Comparator.reverseOrder())
                .limit(limit)
                .toList();
    }

    @Override
    public void save(Meal meal) {
        meals.put(meal.id(), meal);
    }

    @Override
    public void removeMeal(UUID mealId, Instant removedAt) {
        removedMeals.put(mealId, removedAt);
    }

    @Override
    public void markSourced(UUID recipeId, Instant sourcedAt) {
        sourced.putIfAbsent(recipeId, sourcedAt);
    }

    @Override
    public NotebookFacts read(UUID householdId) {
        return new NotebookFacts(
                findByHousehold(householdId).stream()
                        .map(Member::enrolledAt)
                        .filter(Objects::nonNull)
                        .toList(),
                lists.values().stream()
                        .filter(list -> list.finishedAt() != null && belongs(list, householdId))
                        .map(list -> {
                            List<ListItem> taken = findTakenItems(List.of(list.id()));
                            return new NotebookFacts.FinishedList(
                                    list.startedAt(), list.finishedAt(), list.carriedAgain(), taken.size(), (int)
                                            taken.stream()
                                                    .map(ListItem::takenBy)
                                                    .distinct()
                                                    .count());
                        })
                        .toList(),
                stores.values().stream()
                        .filter(store -> store.householdId().equals(householdId))
                        .map(store -> new NotebookFacts.StoreHistory(store.createdAt(), ordered.get(store.id())))
                        .toList(),
                recipes.values().stream()
                        .filter(recipe -> recipe.householdId().equals(householdId))
                        .map(recipe -> new NotebookFacts.RecipeHistory(
                                recipe.id(),
                                recipe.createdAt(),
                                sourced.getOrDefault(
                                        recipe.id(), recipe.sourceUrl() == null ? null : recipe.createdAt()),
                                removedRecipes.get(recipe.id())))
                        .toList(),
                cookings.entrySet().stream()
                        .filter(entry -> entry.getKey().get(0).equals(householdId))
                        .map(entry -> new NotebookFacts.Cooked(
                                entry.getValue().recipeId(), entry.getValue().cookedAt()))
                        .toList(),
                meals.values().stream()
                        .filter(meal -> meal.householdId().equals(householdId))
                        .map(meal -> new NotebookFacts.MealHistory(meal, removedMeals.get(meal.id())))
                        .toList(),
                skips.getOrDefault(householdId, List.of()));
    }

    static final class MovingClock extends Clock {

        private Instant now = Instant.parse("2026-12-22T10:00:00Z");

        void set(String instant) {
            now = Instant.parse(instant);
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
