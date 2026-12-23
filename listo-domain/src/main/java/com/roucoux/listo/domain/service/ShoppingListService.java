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
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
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
    private final ListEventPort events;
    private final Clock clock;

    public ShoppingListService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListEventPort events,
            Clock clock) {
        this.members = members;
        this.households = households;
        this.articles = articles;
        this.lists = lists;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public ListContent list(UUID memberId, UUID storeId) {
        UUID householdId = Memberships.householdOf(members, memberId);
        Store store = Stores.target(households, householdId, storeId);
        return content(householdId, lists.findActive(store.id()));
    }

    @Override
    public ItemChange add(UUID memberId, UUID storeId, UUID mutationId, UUID articleId, int quantity) {
        return add(
                memberId,
                storeId,
                mutationId,
                householdId -> articles.findArticle(householdId, articleId).orElseThrow(ArticleNotFoundException::new),
                quantity);
    }

    @Override
    public ItemChange add(UUID memberId, UUID storeId, UUID mutationId, NewArticle article, int quantity) {
        return add(memberId, storeId, mutationId, householdId -> newArticle(householdId, article), quantity);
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
            return content(active.householdId(), list);
        }
        Instant now = clock.instant();
        ShoppingList archived = list.finished(now);
        lists.save(archived);
        ShoppingList next = ShoppingList.open(list.storeId(), now);
        lists.save(next);
        active.items().stream()
                .filter(item -> !item.isTaken() && !forgottenItemIds.contains(item.id()))
                .forEach(item -> lists.save(item.movedTo(next.id())));
        lists.deleteMutationsBefore(active.householdId(), now.minus(MUTATIONS_KEPT));
        announce(ListEvent.Type.LIST_FINISHED, active, archived, null, null, null);
        return content(active.householdId(), next);
    }

    private ItemChange add(UUID memberId, UUID storeId, UUID mutationId, Function<UUID, Article> wanted, int quantity) {
        Member author = locked(memberId);
        Active active = active(
                author, Stores.target(households, author.householdId(), storeId).id());
        UUID householdId = active.householdId();
        Optional<UUID> applied = lists.findMutatedArticle(householdId, mutationId);
        if (applied.isPresent()) {
            return current(active, applied.get());
        }
        Article article = wanted.apply(householdId).used(quantity);
        articles.save(article);
        Instant now = clock.instant();
        Optional<ListItem> existing = active.item(item -> item.articleId().equals(article.id()));
        ListItem item = existing.map(found -> found.addedAgain(quantity, memberId, now))
                .orElseGet(() -> ListItem.create(active.list().id(), article.id(), quantity, memberId, now));
        lists.saveMutation(householdId, mutationId, article.id(), now);
        if (existing.equals(Optional.of(item))) {
            return new ItemChange(active.list(), line(householdId, item, article));
        }
        lists.save(item);
        existing.ifPresent(active.items()::remove);
        active.items().add(item);
        ShoppingList list = changed(active);
        ListLine line = line(householdId, item, article);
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
                    active.list(), line(active.householdId(), item, articleOf(active.householdId(), item)));
        }
        lists.save(updated);
        active.items().remove(item);
        active.items().add(updated);
        ShoppingList list = changed(active);
        ListLine line = line(active.householdId(), updated, articleOf(active.householdId(), updated));
        announce(type, active, list, line, null, null);
        return new ItemChange(list, line);
    }

    private ItemChange current(Active active, UUID articleId) {
        ListLine line = active.item(item -> item.articleId().equals(articleId))
                .map(item -> line(active.householdId(), item, articleOf(active.householdId(), item)))
                .orElse(null);
        return new ItemChange(active.list(), line);
    }

    private Article newArticle(UUID householdId, NewArticle wanted) {
        Article article = Article.create(householdId, wanted);
        if (articles.hasArticleNamed(householdId, article.name())) {
            throw new ArticleExistsException();
        }
        return article;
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

    private ListLine line(UUID householdId, ListItem item, Article article) {
        Map<UUID, Member> people = membersOf(householdId);
        return new ListLine(item, article, people.get(item.addedBy()), people.get(item.takenBy()));
    }

    private ListContent content(UUID householdId, ShoppingList list) {
        List<ListItem> items = lists.findItems(list.id());
        Map<UUID, Article> known =
                articles
                        .findArticlesById(
                                householdId,
                                items.stream().map(ListItem::articleId).toList())
                        .stream()
                        .collect(Collectors.toMap(Article::id, Function.identity()));
        Map<UUID, Member> people = membersOf(householdId);
        List<ListLine> lines = items.stream()
                .map(item -> new ListLine(
                        item, known.get(item.articleId()), people.get(item.addedBy()), people.get(item.takenBy())))
                .toList();
        return new ListContent(list, !lists.hasFinished(householdId), lines);
    }

    private Map<UUID, Member> membersOf(UUID householdId) {
        return members.findByHousehold(householdId).stream().collect(Collectors.toMap(Member::id, Function.identity()));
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
