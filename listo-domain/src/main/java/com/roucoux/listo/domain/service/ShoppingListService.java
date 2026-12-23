package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.ArticleExistsException;
import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.ItemNotFoundException;
import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListLine;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.in.AddItemUseCase;
import com.roucoux.listo.domain.port.in.ChangeItemUseCase;
import com.roucoux.listo.domain.port.in.FinishListUseCase;
import com.roucoux.listo.domain.port.in.GetListUseCase;
import com.roucoux.listo.domain.port.in.RemoveItemUseCase;
import com.roucoux.listo.domain.port.in.TakeItemUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

public class ShoppingListService
        implements GetListUseCase,
                AddItemUseCase,
                ChangeItemUseCase,
                RemoveItemUseCase,
                TakeItemUseCase,
                FinishListUseCase {

    private static final Duration MUTATIONS_KEPT = Duration.ofDays(30);

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final ArticleRepositoryPort articles;
    private final ShoppingListRepositoryPort lists;
    private final ListRecipeRepositoryPort listRecipes;
    private final ListViews views;
    private final CatalogueChanges catalogue;
    private final ListEventPort events;
    private final Clock clock;

    public ShoppingListService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListRecipeRepositoryPort listRecipes,
            RecipeRepositoryPort recipes,
            ListEventPort events,
            Clock clock) {
        this.members = members;
        this.households = households;
        this.articles = articles;
        this.lists = lists;
        this.listRecipes = listRecipes;
        this.views = new ListViews(members, articles, lists, listRecipes);
        this.events = events;
        this.catalogue = new CatalogueChanges(articles, lists, recipes, events, clock);
        this.clock = clock;
    }

    @Override
    public ListContent list(UUID memberId, UUID storeId) {
        UUID householdId = Memberships.householdOf(members, memberId);
        Store store = Stores.target(households, householdId, storeId);
        return views.content(householdId, lists.findActive(store.id()));
    }

    @Override
    public ItemChange add(UUID memberId, UUID storeId, UUID mutationId, UUID articleId, int quantity) {
        return add(
                memberId,
                storeId,
                mutationId,
                active -> articles.findArticle(active.householdId(), articleId)
                        .orElseThrow(ArticleNotFoundException::new),
                quantity);
    }

    @Override
    public ItemChange add(UUID memberId, UUID storeId, UUID mutationId, NewArticle article, int quantity) {
        return add(memberId, storeId, mutationId, active -> newArticle(active, article), quantity);
    }

    @Override
    public ItemChange change(UUID memberId, UUID itemId, int quantity) {
        return update(memberId, itemId, item -> item.withQuantity(quantity), ListEvent.Type.ITEM_CHANGED);
    }

    @Override
    public ItemChange take(UUID memberId, UUID itemId, boolean taken) {
        UnaryOperator<ListItem> change = item -> {
            if (taken == item.isTaken()) {
                return item;
            }
            return taken ? item.takenBy(memberId, clock.instant()) : item.putBack();
        };
        return update(memberId, itemId, change, taken ? ListEvent.Type.ITEM_TAKEN : ListEvent.Type.ITEM_CHANGED);
    }

    @Override
    public ItemChange remove(UUID memberId, UUID itemId) {
        Member author = locked(memberId);
        Store store = lists.findListOfItem(author.householdId(), itemId)
                .flatMap(list -> households.findStore(author.householdId(), list.storeId()))
                .orElseGet(() -> Stores.target(households, author.householdId(), null));
        Active active = active(author, store.id());
        Optional<ListItem> found = active.item(item -> item.id().equals(itemId));
        if (found.isEmpty()) {
            return new ItemChange(active.list(), null);
        }
        listRecipes.deleteShares(itemId);
        lists.deleteItem(itemId);
        active.items().remove(found.get());
        ShoppingList list = changed(active);
        announce(ListEvent.Type.ITEM_REMOVED, active, list, null, itemId, null);
        return new ItemChange(list, null);
    }

    @Override
    public ListContent finish(UUID memberId, UUID listId, Set<UUID> forgottenItemIds) {
        Member author = locked(memberId);
        Store store = lists.findList(author.householdId(), listId)
                .flatMap(found -> households.findStore(author.householdId(), found.storeId()))
                .orElseThrow(StoreNotFoundException::new);
        Active active = active(author, store.id());
        ShoppingList list = active.list();
        if (!list.id().equals(listId)) {
            return views.content(active.householdId(), list);
        }
        Instant now = clock.instant();
        List<ListItem> carried = active.items().stream()
                .filter(item -> !item.isTaken() && !forgottenItemIds.contains(item.id()))
                .toList();
        ShoppingList archived = list.finished(
                now,
                carried.size(),
                (int) carried.stream().filter(item -> item.carried() > 0).count(),
                completeRecipes(active));
        lists.save(archived);
        ShoppingList next = ShoppingList.open(list.storeId(), now);
        lists.save(next);
        carryRecipes(list.id(), next.id(), carried);
        carried.forEach(item -> lists.save(item.movedTo(next.id())));
        lists.deleteMutationsBefore(active.householdId(), now.minus(MUTATIONS_KEPT));
        announce(ListEvent.Type.LIST_FINISHED, active, archived, null, null, null);
        return views.content(active.householdId(), next);
    }

    private ItemChange add(
            UUID memberId, UUID storeId, UUID mutationId, Function<Active, Article> wanted, int quantity) {
        Member author = locked(memberId);
        Active active = active(
                author, Stores.target(households, author.householdId(), storeId).id());
        UUID householdId = active.householdId();
        Optional<UUID> applied = lists.findMutatedArticle(householdId, mutationId);
        if (applied.isPresent()) {
            return current(active, applied.get());
        }
        if (lists.hasMutation(householdId, mutationId)) {
            return new ItemChange(active.list(), null);
        }
        Article article = wanted.apply(active).used(quantity);
        articles.save(article);
        Instant now = clock.instant();
        Optional<ListItem> existing = active.item(item -> item.articleId().equals(article.id()));
        ListItem item = existing.map(found -> found.addedAgain(quantity, memberId, now))
                .orElseGet(() -> ListItem.create(active.list().id(), article.id(), quantity, memberId, now));
        lists.saveMutation(householdId, mutationId, article.id(), now);
        if (existing.equals(Optional.of(item))) {
            return new ItemChange(active.list(), views.line(householdId, item, article));
        }
        lists.save(item);
        if (existing.map(ListItem::isTaken).orElse(false)) {
            listRecipes.deleteShares(item.id());
        }
        existing.ifPresent(active.items()::remove);
        active.items().add(item);
        ShoppingList list = changed(active);
        ListLine line = views.line(householdId, item, article);
        announce(ListEvent.Type.ITEM_ADDED, active, list, line, null, mutationId);
        return new ItemChange(list, line);
    }

    private ItemChange update(UUID memberId, UUID itemId, UnaryOperator<ListItem> change, ListEvent.Type type) {
        Member author = locked(memberId);
        ShoppingList holding = lists.findListOfItem(author.householdId(), itemId)
                .filter(list -> list.finishedAt() == null)
                .filter(list -> households
                        .findStore(author.householdId(), list.storeId())
                        .isPresent())
                .orElseThrow(ItemNotFoundException::new);
        Active active = active(author, holding.storeId());
        ListItem item = active.item(candidate -> candidate.id().equals(itemId)).orElseThrow(ItemNotFoundException::new);
        ListItem updated = change.apply(item);
        if (updated.equals(item)) {
            return new ItemChange(
                    active.list(), views.line(active.householdId(), item, articleOf(active.householdId(), item)));
        }
        lists.save(updated);
        if (updated.quantity() < item.quantity()) {
            lowerShares(active.list().id(), updated);
        }
        active.items().remove(item);
        active.items().add(updated);
        ShoppingList list = changed(active);
        ListLine line = views.line(active.householdId(), updated, articleOf(active.householdId(), updated));
        announce(type, active, list, line, null, null);
        return new ItemChange(list, line);
    }

    private void lowerShares(UUID listId, ListItem item) {
        List<Share> shares = listRecipes.findShares(listId).stream()
                .filter(share -> share.itemId().equals(item.id()))
                .sorted(Comparator.comparing(Share::recipeId))
                .toList();
        long brought = shares.stream().mapToLong(Share::quantity).sum();
        if (brought <= item.quantity()) {
            return;
        }
        long left = item.quantity()
                - shares.stream()
                        .mapToLong(share -> (long) share.quantity() * item.quantity() / brought)
                        .sum();
        List<Share> byRemainder = shares.stream()
                .sorted(Comparator.comparingLong((Share share) -> (long) share.quantity() * item.quantity() % brought)
                        .reversed())
                .toList();
        for (int index = 0; index < byRemainder.size(); index++) {
            Share share = byRemainder.get(index);
            int lowered = (int) ((long) share.quantity() * item.quantity() / brought) + (index < left ? 1 : 0);
            if (lowered == 0) {
                listRecipes.deleteShare(item.id(), share.recipeId());
            } else {
                listRecipes.saveShare(new Share(item.id(), share.recipeId(), lowered));
            }
        }
    }

    private int completeRecipes(Active active) {
        Set<UUID> left = active.items().stream()
                .filter(item -> !item.isTaken())
                .map(ListItem::id)
                .collect(Collectors.toSet());
        Map<UUID, List<Share>> brought =
                listRecipes.findShares(active.list().id()).stream().collect(Collectors.groupingBy(Share::recipeId));
        return (int) brought.values().stream()
                .filter(shares -> shares.stream().noneMatch(share -> left.contains(share.itemId())))
                .count();
    }

    private void carryRecipes(UUID finishedId, UUID nextId, List<ListItem> carried) {
        Set<UUID> moved = carried.stream().map(ListItem::id).collect(Collectors.toSet());
        Set<UUID> brought = listRecipes.findShares(finishedId).stream()
                .filter(share -> moved.contains(share.itemId()))
                .map(Share::recipeId)
                .collect(Collectors.toSet());
        listRecipes.findListRecipes(finishedId).stream()
                .filter(recipe -> brought.contains(recipe.recipeId()))
                .forEach(recipe -> listRecipes.saveListRecipe(nextId, recipe));
    }

    private ItemChange current(Active active, UUID articleId) {
        ListLine line = active.item(item -> item.articleId().equals(articleId))
                .map(item -> views.line(active.householdId(), item, articleOf(active.householdId(), item)))
                .orElse(null);
        return new ItemChange(active.list(), line);
    }

    private Article newArticle(Active active, NewArticle wanted) {
        Article article = Article.create(active.householdId(), wanted);
        if (articles.hasArticleNamed(active.householdId(), article.name())) {
            throw new ArticleExistsException();
        }
        return catalogue
                .bringBack(active.author(), article, active.list().storeId())
                .orElse(article);
    }

    private Member locked(UUID memberId) {
        Member author = Memberships.housedMember(members, memberId);
        households.lock(author.householdId());
        return author;
    }

    private Active active(Member author, UUID storeId) {
        ShoppingList list = lists.findActive(storeId);
        return new Active(author, list, new ArrayList<>(lists.findItems(list.id())));
    }

    private void announce(
            ListEvent.Type type, Active active, ShoppingList list, ListLine line, UUID itemId, UUID mutationId) {
        events.publish(new ListEvent(type, active.householdId(), list, active.author(), line, itemId, mutationId));
    }

    private ShoppingList changed(Active active) {
        ShoppingList list = active.list().changed(active.items().stream().anyMatch(ListItem::isTaken), clock.instant());
        lists.save(list);
        return list;
    }

    private Article articleOf(UUID householdId, ListItem item) {
        return articles.findArticle(householdId, item.articleId()).orElseThrow();
    }

    private record Active(Member author, ShoppingList list, List<ListItem> items) {

        UUID householdId() {
            return author.householdId();
        }

        Optional<ListItem> item(Predicate<ListItem> wanted) {
            return items.stream().filter(wanted).findFirst();
        }
    }
}
